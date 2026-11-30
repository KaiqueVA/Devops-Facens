package br.facens.gamificacao.gateway.rotas;

import br.facens.gamificacao.gateway.seguranca.Papel;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.cloud.gateway.support.RouteMetadataUtils;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * Rotas do gateway (C4 da AF):
 * <ol>
 *   <li>{@code /api/agentes/**} → agente-service (RF04), com timeout maior porque espera o LLM;</li>
 *   <li>rotas de API do Core que devolvem dados de pessoas → Core, com mascaramento (RNF03);</li>
 *   <li>todo o resto (front, Swagger, demais rotas) → Core, sem tocar no corpo.</li>
 * </ol>
 */
@Configuration
class RotasConfig {

    static final String[] ROTAS_COM_DADOS_PESSOAIS = {"/alunos", "/alunos/**", "/ranking", "/ranking/**", "/api/**"};

    @Bean
    RouteLocator rotas(RouteLocatorBuilder builder, RotasProperties props, ObjectMapper json) {
        MascaramentoDeDadosPessoais mascaramento = new MascaramentoDeDadosPessoais(json);
        return builder.routes()
                .route("agentes", r -> r.order(0)
                        .path("/api/agentes/**")
                        .metadata(RouteMetadataUtils.RESPONSE_TIMEOUT_ATTR, props.agenteTimeoutMs())
                        .uri(props.agenteUrl()))
                .route("core-api", r -> r.order(1)
                        .path(ROTAS_COM_DADOS_PESSOAIS)
                        .filters(f -> f.preserveHostHeader()
                                .modifyResponseBody(String.class, String.class,
                                        (exchange, corpo) -> mascararSeColaborador(mascaramento, exchange, corpo)))
                        .uri(props.coreUrl()))
                .route("core", r -> r.order(2)
                        .path("/**")
                        // Host original: redirects e o "servers" do Swagger apontam para o gateway, nao para app:8080
                        .filters(f -> f.preserveHostHeader())
                        .uri(props.coreUrl()))
                .build();
    }

    /** O gestor ve os dados completos (gestao da plataforma); os demais papeis so veem os proprios. */
    static Mono<String> mascararSeColaborador(MascaramentoDeDadosPessoais mascaramento,
                                              ServerWebExchange exchange, String corpo) {
        if (corpo == null) {
            return Mono.empty();
        }
        String papel = exchange.getAttribute(IdentidadeDoUsuarioFilter.ATRIBUTO_PAPEL);
        if (Papel.GESTOR.name().equals(papel)) {
            return Mono.just(corpo);
        }
        Long usuarioId = exchange.getAttribute(IdentidadeDoUsuarioFilter.ATRIBUTO_USUARIO_ID);
        return Mono.just(mascaramento.mascarar(corpo, usuarioId));
    }

    @ConfigurationProperties("rotas")
    record RotasProperties(String coreUrl, String agenteUrl, long agenteTimeoutMs) {
    }
}
