package br.facens.gamificacao.gateway.rotas;

import java.time.Duration;
import org.springframework.cloud.gateway.config.HttpClientCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * O Reactor Netty tem cache de DNS proprio. Quando um servico e recriado no compose (deploy
 * independente do ADR-006, {@code up --no-deps}), ele ganha outro IP e o gateway seguia tentando
 * o IP antigo: "connection timed out ... agente-service/172.20.0.15" (achado do lab do RF04).
 * Com o cache limitado a poucos segundos, o gateway acha o container novo logo depois do deploy.
 */
@Configuration
class HttpClientConfig {

    static final Duration TTL_MAXIMO_DNS = Duration.ofSeconds(5);

    @Bean
    HttpClientCustomizer dnsComCacheCurto() {
        return cliente -> cliente.resolver(spec -> spec
                .cacheMaxTimeToLive(TTL_MAXIMO_DNS)
                .cacheNegativeTimeToLive(Duration.ZERO));
    }
}
