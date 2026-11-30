package br.facens.gamificacao.gateway.rotas;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

/**
 * Log de acesso de toda requisicao, inclusive as barradas com 401/403.
 *
 * <p>So metodo, caminho (sem query string), status, id e papel do usuario e duracao.
 * Corpo, query string e cabecalhos nunca vao para o log: e ali que ficariam e-mail, CPF e token.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
class LogDeAcessoFilter implements WebFilter {

    private static final Logger log = LoggerFactory.getLogger("acesso");

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        long inicio = System.nanoTime();
        return chain.filter(exchange).doFinally(sinal -> {
            if (exchange.getRequest().getPath().value().startsWith("/actuator/")) {
                return; // healthcheck e scrape do Prometheus a cada poucos segundos: so ruido
            }
            Object usuarioId = exchange.getAttribute(IdentidadeDoUsuarioFilter.ATRIBUTO_USUARIO_ID);
            Object papel = exchange.getAttribute(IdentidadeDoUsuarioFilter.ATRIBUTO_PAPEL);
            var status = exchange.getResponse().getStatusCode();
            log.info("{} {} -> {} usuarioId={} papel={} {}ms",
                    exchange.getRequest().getMethod(),
                    exchange.getRequest().getPath().value(),
                    status == null ? "-" : status.value(),
                    usuarioId == null ? "-" : usuarioId,
                    papel == null ? "-" : papel,
                    (System.nanoTime() - inicio) / 1_000_000);
        });
    }
}
