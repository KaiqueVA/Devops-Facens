package br.facens.gamificacao.treinamento.adapter.rabbit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;

import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

@ExtendWith(MockitoExtension.class)
class RabbitPublicadorDeTreinamentoTest {

    @Mock
    private RabbitTemplate rabbitTemplate;

    @Captor
    private ArgumentCaptor<Map<String, Object>> mensagemCaptor;

    @Test
    @DisplayName("CT-RABBIT-TRN-01 - publica no exchange ml.treinamento com a rota 'solicitado'")
    void publicaNaRotaSolicitado() {
        RabbitPublicadorDeTreinamento publicador = new RabbitPublicadorDeTreinamento(rabbitTemplate);
        Instant agora = Instant.parse("2026-01-01T10:00:00Z");

        publicador.publicarSolicitacao(5L, "classificador-competencia", agora);

        verify(rabbitTemplate).convertAndSend(eq(RabbitTreinamentoConfig.EXCHANGE),
                eq(RabbitTreinamentoConfig.ROTA_SOLICITADO), (Object) mensagemCaptor.capture());
        Map<String, Object> mensagem = mensagemCaptor.getValue();
        assertEquals(5L, mensagem.get("treinamentoId"));
        assertEquals("classificador-competencia", mensagem.get("modelo"));
        assertEquals(agora.toString(), mensagem.get("solicitadoEm"));
    }
}
