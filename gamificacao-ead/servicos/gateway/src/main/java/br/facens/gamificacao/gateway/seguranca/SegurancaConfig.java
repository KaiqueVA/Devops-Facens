package br.facens.gamificacao.gateway.seguranca;

import br.facens.gamificacao.gateway.rotas.IdentidadeDoUsuarioFilter;
import java.nio.charset.StandardCharsets;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.converter.Converter;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.ReactiveAuthorizationManager;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.oauth2.server.resource.authentication.ReactiveJwtAuthenticationConverterAdapter;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.web.server.ServerAuthenticationEntryPoint;
import org.springframework.security.web.server.authorization.AuthorizationContext;
import org.springframework.security.web.server.authorization.ServerAccessDeniedHandler;
import org.springframework.security.web.server.context.NoOpServerSecurityContextRepository;
import org.springframework.security.web.server.savedrequest.NoOpServerRequestCache;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * Regras de acesso do RNF03. O JWT e validado em tudo, menos login, front, documentacao e health.
 *
 * <ul>
 *   <li>So o GESTOR pede treinamento (RF05), classifica competencia, matricula, premia o forum
 *       e acessa as rotas administrativas (outbox, analytics, IoT, actuator do Core).</li>
 *   <li>O COLABORADOR so le e altera os proprios dados: {@code /alunos/{id}/**} e
 *       {@code /api/colaboradores/{id}/**} exigem {@code id == usuarioId} do token.</li>
 *   <li>O resto (ranking, assistente, agentes, leitura de treinamentos) exige so estar autenticado;
 *       o agente-service aplica a sua propria lista de ferramentas por papel (RF04).</li>
 * </ul>
 */
@Configuration
@EnableWebFluxSecurity
class SegurancaConfig {

    private static final Logger auditoria = LoggerFactory.getLogger("auditoria.acesso");

    static final String GESTOR = Papel.GESTOR.name();

    @Bean
    SecurityWebFilterChain cadeiaDeSeguranca(ServerHttpSecurity http, ReactiveJwtDecoder decoder) {
        ServerAuthenticationEntryPoint semToken = (exchange, e) ->
                responderJson(exchange, HttpStatus.UNAUTHORIZED, "token ausente, invalido ou expirado");
        ServerAccessDeniedHandler negado = (exchange, e) -> exchange.getPrincipal()
                .doOnNext(p -> {
                    if (p instanceof JwtAuthenticationToken token) { // o log de acesso mostra quem foi barrado
                        exchange.getAttributes().put(IdentidadeDoUsuarioFilter.ATRIBUTO_USUARIO_ID,
                                token.getToken().getClaims().get(Autenticacao.CLAIM_USUARIO_ID));
                        exchange.getAttributes().put(IdentidadeDoUsuarioFilter.ATRIBUTO_PAPEL,
                                token.getToken().getClaimAsString(Autenticacao.CLAIM_PAPEL));
                    }
                    auditoria.warn("acesso negado usuario={} {} {}", p.getName(),
                            exchange.getRequest().getMethod(), exchange.getRequest().getPath().value());
                })
                .then(responderJson(exchange, HttpStatus.FORBIDDEN, "seu papel nao permite esta operacao"));

        return http
                // API stateless com Bearer token: sem sessao, sem cookie, sem CSRF
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .httpBasic(ServerHttpSecurity.HttpBasicSpec::disable)
                .formLogin(ServerHttpSecurity.FormLoginSpec::disable)
                .logout(ServerHttpSecurity.LogoutSpec::disable)
                .securityContextRepository(NoOpServerSecurityContextRepository.getInstance())
                .requestCache(c -> c.requestCache(NoOpServerRequestCache.getInstance()))
                .authorizeExchange(regras -> regras
                        // publico: login, front estatico, documentacao e health
                        .pathMatchers(HttpMethod.POST, "/api/auth/login").permitAll()
                        .pathMatchers(HttpMethod.GET, "/", "/index.html", "/favicon.ico",
                                "/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**").permitAll()
                        .pathMatchers(HttpMethod.GET, "/actuator/health", "/actuator/health/**",
                                "/actuator/prometheus").permitAll()

                        // so GESTOR
                        .pathMatchers(HttpMethod.POST, "/api/treinamentos", "/api/treinamentos/**").hasRole(GESTOR)
                        .pathMatchers(HttpMethod.POST, "/api/competencias/classificacoes").hasRole(GESTOR)
                        .pathMatchers(HttpMethod.POST, "/alunos", "/alunos/forum/premiacao").hasRole(GESTOR)
                        .pathMatchers("/eventos/**", "/analytics/**", "/iot/**", "/actuator/**").hasRole(GESTOR)

                        // colaborador so nos proprios dados
                        .pathMatchers("/alunos/{id}", "/alunos/{id}/**",
                                "/api/colaboradores/{id}", "/api/colaboradores/{id}/**").access(donoOuGestor())

                        .anyExchange().authenticated())
                .oauth2ResourceServer(rs -> rs
                        .jwt(jwt -> jwt.jwtDecoder(decoder).jwtAuthenticationConverter(conversorDePapel()))
                        .authenticationEntryPoint(semToken)
                        .accessDeniedHandler(negado))
                .exceptionHandling(e -> e.authenticationEntryPoint(semToken).accessDeniedHandler(negado))
                .build();
    }

    /** Claim {@code papel} vira a autoridade {@code ROLE_<papel>}. */
    static Converter<Jwt, Mono<AbstractAuthenticationToken>> conversorDePapel() {
        JwtGrantedAuthoritiesConverter papeis = new JwtGrantedAuthoritiesConverter();
        papeis.setAuthoritiesClaimName(Autenticacao.CLAIM_PAPEL);
        papeis.setAuthorityPrefix("ROLE_");
        JwtAuthenticationConverter conversor = new JwtAuthenticationConverter();
        conversor.setJwtGrantedAuthoritiesConverter(papeis);
        return new ReactiveJwtAuthenticationConverterAdapter(conversor);
    }

    /** Libera se o token for de GESTOR ou se o {@code {id}} da URL for o {@code usuarioId} do token. */
    static ReactiveAuthorizationManager<AuthorizationContext> donoOuGestor() {
        return (autenticacao, contexto) -> autenticacao
                .filter(Authentication::isAuthenticated)
                .filter(JwtAuthenticationToken.class::isInstance)
                .cast(JwtAuthenticationToken.class)
                .map(token -> new AuthorizationDecision(
                        temPapel(token, Papel.GESTOR) || ehDono(token, contexto.getVariables().get("id"))))
                .defaultIfEmpty(new AuthorizationDecision(false));
    }

    static boolean temPapel(Authentication auth, Papel papel) {
        return auth.getAuthorities().stream().anyMatch(a -> papel.autoridade().equals(a.getAuthority()));
    }

    private static boolean ehDono(JwtAuthenticationToken token, Object idDaUrl) {
        Object usuarioId = token.getToken().getClaims().get(Autenticacao.CLAIM_USUARIO_ID);
        return usuarioId != null && idDaUrl != null && String.valueOf(usuarioId).equals(String.valueOf(idDaUrl));
    }

    static Mono<Void> responderJson(ServerWebExchange exchange, HttpStatus status, String mensagem) {
        var resposta = exchange.getResponse();
        resposta.setStatusCode(status);
        resposta.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        if (status == HttpStatus.UNAUTHORIZED) {
            resposta.getHeaders().set(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        }
        byte[] corpo = ("{\"erro\":\"" + mensagem + "\"}").getBytes(StandardCharsets.UTF_8);
        return resposta.writeWith(Mono.just(resposta.bufferFactory().wrap(corpo)));
    }
}
