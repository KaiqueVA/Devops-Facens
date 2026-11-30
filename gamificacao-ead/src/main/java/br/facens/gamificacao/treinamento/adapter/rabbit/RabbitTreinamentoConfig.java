package br.facens.gamificacao.treinamento.adapter.rabbit;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Topologia da fila de treino (RF05/RNF02, ADR-008): exchange direct durable com duas filas
 * (solicitacao e status) e uma DLQ para a solicitacao que falhar repetidamente. Tudo durable
 * e com conversor JSON, para sobreviver a um restart do RabbitMQ e trafegar o mesmo contrato
 * usado pelo ml-service (Python).
 */
@Configuration
public class RabbitTreinamentoConfig {

    public static final String EXCHANGE = "ml.treinamento";
    public static final String FILA_SOLICITADO = "ml.treinamento.solicitado";
    public static final String FILA_STATUS = "ml.treinamento.status";
    public static final String DLQ_SOLICITADO = "ml.treinamento.solicitado.dlq";
    public static final String ROTA_SOLICITADO = "solicitado";
    public static final String ROTA_STATUS = "status";

    @Bean
    public MessageConverter conversorJson() {
        return new Jackson2JsonMessageConverter();
    }

    @Bean
    public DirectExchange exchangeTreinamento() {
        return new DirectExchange(EXCHANGE, true, false);
    }

    @Bean
    public Queue filaSolicitado() {
        // sem exchange proprio para a DLQ: toda fila esta ligada por padrao ao exchange default (""),
        // com routing key = nome da fila, entao "x-dead-letter-routing-key" = nome da DLQ basta.
        return QueueBuilder.durable(FILA_SOLICITADO)
                .withArgument("x-dead-letter-exchange", "")
                .withArgument("x-dead-letter-routing-key", DLQ_SOLICITADO)
                .build();
    }

    @Bean
    public Queue dlqSolicitado() {
        return QueueBuilder.durable(DLQ_SOLICITADO).build();
    }

    @Bean
    public Queue filaStatus() {
        return QueueBuilder.durable(FILA_STATUS).build();
    }

    @Bean
    public Binding bindingSolicitado(Queue filaSolicitado, DirectExchange exchangeTreinamento) {
        return BindingBuilder.bind(filaSolicitado).to(exchangeTreinamento).with(ROTA_SOLICITADO);
    }

    @Bean
    public Binding bindingStatus(Queue filaStatus, DirectExchange exchangeTreinamento) {
        return BindingBuilder.bind(filaStatus).to(exchangeTreinamento).with(ROTA_STATUS);
    }
}
