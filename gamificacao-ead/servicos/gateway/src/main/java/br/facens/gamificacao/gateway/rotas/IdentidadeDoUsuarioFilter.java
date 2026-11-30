package br.facens.gamificacao.gateway.rotas;

import br.facens.gamificacao.gateway.seguranca.Autenticacao;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * Repassa a identidade do token aos servicos: {@code X-Usuario-Id} e {@code X-Usuario-Papel}.
 * O {@code Authorization: Bearer} segue junto (o agente-service chama o Core com o JWT do usuario).
 *
 * <p>Os mesmos cabecalhos vindos do cliente sao sempre descartados: so o gateway pode afirmar
 * quem e o usuario.
 */
@Component
public class IdentidadeDoUsuarioFilter implements GlobalFilter, Ordered {

    public static final String CABECALHO_USUARIO_ID = "X-Usuario-Id";
    public static final String CABECALHO_PAPEL = "X-Usuario-Papel";
    public static final String ATRIBUTO_USUARIO_ID = "gateway.usuarioId";
    public static final String ATRIBUTO_PAPEL = "gateway.papel";

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        return ReactiveSecurityContextHolder.getContext()
                .map(ctx -> ctx.getAuthentication())
                .filter(JwtAuthenticationToken.class::isInstance)
                .cast(JwtAuthenticationToken.class)
                .map(token -> comIdentidade(exchange, token))
                .defaultIfEmpty(semIdentidade(exchange))
                .flatMap(chain::filter);
    }

    private static ServerWebExchange comIdentidade(ServerWebExchange exchange, JwtAuthenticationToken token) {
        Object usuarioId = token.getToken().getClaims().get(Autenticacao.CLAIM_USUARIO_ID);
        String papel = token.getToken().getClaimAsString(Autenticacao.CLAIM_PAPEL);
        exchange.getAttributes().put(ATRIBUTO_USUARIO_ID, usuarioId == null ? null : Long.valueOf(usuarioId.toString()));
        exchange.getAttributes().put(ATRIBUTO_PAPEL, papel);
        return exchange.mutate().request(r -> r.headers(h -> {
            h.remove(CABECALHO_USUARIO_ID);
            h.remove(CABECALHO_PAPEL);
            if (usuarioId != null) {
                h.set(CABECALHO_USUARIO_ID, usuarioId.toString());
            }
            if (papel != null) {
                h.set(CABECALHO_PAPEL, papel);
            }
        })).build();
    }

    private static ServerWebExchange semIdentidade(ServerWebExchange exchange) {
        return exchange.mutate().request(r -> r.headers(h -> {
            h.remove(CABECALHO_USUARIO_ID);
            h.remove(CABECALHO_PAPEL);
        })).build();
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE + 100;
    }
}
