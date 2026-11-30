package br.facens.gamificacao.treinamento.adapter.rabbit;

import br.facens.gamificacao.treinamento.application.SolicitacaoDeTreinamentoService;
import br.facens.gamificacao.treinamento.domain.StatusTreinamento;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/**
 * Adapter de entrada: consome {@code ml.treinamento.status}, publicada pelo ml-service, e
 * atualiza o pedido de treino (RF05, ADR-008). A idempotencia (status repetido ou fora de
 * ordem) e resolvida no dominio, em {@code SolicitacaoDeTreinamentoService.atualizarStatus}.
 */
@Component
public class StatusTreinamentoListener {

    private static final Logger LOG = LoggerFactory.getLogger(StatusTreinamentoListener.class);

    private final SolicitacaoDeTreinamentoService service;

    public StatusTreinamentoListener(SolicitacaoDeTreinamentoService service) {
        this.service = service;
    }

    @RabbitListener(queues = RabbitTreinamentoConfig.FILA_STATUS)
    public void receber(StatusTreinamentoMensagem mensagem) {
        try {
            StatusTreinamento status = StatusTreinamento.valueOf(mensagem.status());
            service.atualizarStatus(mensagem.treinamentoId(), status, mensagem.modeloVersao(), mensagem.acuracia(),
                    mensagem.mensagem());
        } catch (IllegalArgumentException e) {
            LOG.warn("Status desconhecido recebido para o treinamento {}: {}", mensagem.treinamentoId(),
                    mensagem.status());
        }
    }
}
