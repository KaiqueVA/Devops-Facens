package br.facens.gamificacao.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * AF RNF03 (ADR-009): ponto unico de entrada da plataforma.
 *
 * <p>Emite o JWT no login, valida o token em toda rota protegida, aplica as regras por papel,
 * repassa a identidade aos servicos ({@code X-Usuario-Id}) e mascara dados pessoais que nao
 * sao do proprio usuario.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class GatewayApplication {

    public static void main(String[] args) {
        SpringApplication.run(GatewayApplication.class, args);
    }
}
