package br.facens.gamificacao.treinamento.adapter.rabbit;

import br.facens.gamificacao.treinamento.application.port.PublicadorDeTreinamento;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

/**
 * Adapter de saida: publica a solicitacao de treino no exchange {@code ml.treinamento}
 * (RF05/RNF02, ADR-008). Publicar aqui so depende do broker estar no ar - nao do
 * ml-service, que e quem consome {@code ml.treinamento.solicitado}.
 */
@Component
public class RabbitPublicadorDeTreinamento implements PublicadorDeTreinamento {

    private final RabbitTemplate rabbitTemplate;

    public RabbitPublicadorDeTreinamento(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    @Override
    public void publicarSolicitacao(Long treinamentoId, String modelo, Instant solicitadoEm) {
        Map<String, Object> mensagem = new LinkedHashMap<>();
        mensagem.put("treinamentoId", treinamentoId);
        mensagem.put("modelo", modelo);
        mensagem.put("solicitadoEm", solicitadoEm.toString());
        rabbitTemplate.convertAndSend(RabbitTreinamentoConfig.EXCHANGE, RabbitTreinamentoConfig.ROTA_SOLICITADO,
                mensagem);
    }
}
