package br.facens.gamificacao.treinamento.adapter.rabbit;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import br.facens.gamificacao.treinamento.application.SolicitacaoDeTreinamentoService;
import br.facens.gamificacao.treinamento.domain.StatusTreinamento;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class StatusTreinamentoListenerTest {

    @Mock
    private SolicitacaoDeTreinamentoService service;

    @Test
    @DisplayName("CT-RABBIT-TRN-02 - repassa o status recebido para o service")
    void repassaStatusRecebido() {
        StatusTreinamentoListener listener = new StatusTreinamentoListener(service);

        listener.receber(new StatusTreinamentoMensagem(5L, "CONCLUIDO", "v3", 0.93, null));

        verify(service).atualizarStatus(5L, StatusTreinamento.CONCLUIDO, "v3", 0.93, null);
    }

    @Test
    @DisplayName("CT-RABBIT-TRN-03 - status desconhecido e descartado sem chamar o service")
    void statusDesconhecidoEDescartado() {
        StatusTreinamentoListener listener = new StatusTreinamentoListener(service);

        listener.receber(new StatusTreinamentoMensagem(5L, "QUALQUER_COISA", null, null, null));

        verifyNoInteractions(service);
    }
}
