package br.facens.gamificacao.agente;

import java.time.Clock;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.context.annotation.Bean;

/**
 * AF RF04 (ADR-010): agente de orientacao com Spring AI que so age com autorizacao do usuario.
 * Fica atras do gateway (ADR-009): a porta 8085 nao e publicada no compose.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class AgenteApplication {

    public static void main(String[] args) {
        SpringApplication.run(AgenteApplication.class, args);
    }

    @Bean
    Clock relogio() {
        return Clock.systemUTC();
    }
}
