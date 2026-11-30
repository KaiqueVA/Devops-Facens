package br.facens.gamificacao.treinamento.adapter.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import br.facens.gamificacao.treinamento.adapter.web.dto.SolicitarTreinamentoRequest;
import br.facens.gamificacao.treinamento.adapter.web.dto.TreinamentoResponse;
import br.facens.gamificacao.treinamento.application.SolicitacaoDeTreinamentoService;
import br.facens.gamificacao.treinamento.application.TreinamentoNaoEncontradoException;
import br.facens.gamificacao.treinamento.domain.StatusTreinamento;
import br.facens.gamificacao.treinamento.domain.Treinamento;
import br.facens.gamificacao.treinamento.domain.TreinamentoInvalidoException;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

@ExtendWith(MockitoExtension.class)
class TreinamentoControllerTest {

    @Mock
    private SolicitacaoDeTreinamentoService service;

    private TreinamentoController controller;

    @BeforeEach
    void setUp() {
        controller = new TreinamentoController(service);
    }

    @Test
    @DisplayName("CT-API-TRN-01 - POST /api/treinamentos retorna 202 com o id e PENDENTE")
    void solicitarRetorna202() {
        Treinamento t = new Treinamento("classificador-competencia", Instant.now());
        when(service.solicitar(eq("classificador-competencia"))).thenReturn(t);

        ResponseEntity<TreinamentoResponse> resposta = controller.solicitar(
                new SolicitarTreinamentoRequest("classificador-competencia"));

        assertEquals(HttpStatus.ACCEPTED, resposta.getStatusCode());
        assertEquals("PENDENTE", resposta.getBody().status());
    }

    @Test
    @DisplayName("CT-API-TRN-02 - modelo em branco e invalido antes de chamar o service")
    void modeloEmBrancoLancaInvalido() {
        assertThrows(TreinamentoInvalidoException.class,
                () -> controller.solicitar(new SolicitarTreinamentoRequest(" ")));
        assertThrows(TreinamentoInvalidoException.class, () -> controller.solicitar(null));
    }

    @Test
    @DisplayName("CT-API-TRN-03 - GET /api/treinamentos lista as solicitacoes")
    void listarDevolveLista() {
        Treinamento t = new Treinamento("classificador-competencia", Instant.now());
        when(service.listar()).thenReturn(List.of(t));

        List<TreinamentoResponse> resposta = controller.listar();

        assertEquals(1, resposta.size());
    }

    @Test
    @DisplayName("CT-API-TRN-04 - GET /api/treinamentos/{id} consulta o andamento")
    void consultarDevolveTreinamento() {
        Treinamento t = new Treinamento("classificador-competencia", Instant.now());
        t.atualizarStatus(StatusTreinamento.EM_TREINAMENTO, null, null, null, Instant.now());
        when(service.consultar(anyLong())).thenReturn(t);

        TreinamentoResponse resposta = controller.consultar(1L);

        assertEquals("EM_TREINAMENTO", resposta.status());
    }

    @Test
    @DisplayName("CT-API-TRN-05 - handler traduz TreinamentoInvalidoException em 400")
    void handlerInvalidoRetorna400() {
        ResponseEntity<?> resposta = controller.invalido(new TreinamentoInvalidoException("modelo e obrigatorio"));

        assertEquals(HttpStatus.BAD_REQUEST, resposta.getStatusCode());
    }

    @Test
    @DisplayName("CT-API-TRN-06 - handler traduz TreinamentoNaoEncontradoException em 404")
    void handlerNaoEncontradoRetorna404() {
        ResponseEntity<?> resposta = controller.naoEncontrado(new TreinamentoNaoEncontradoException(99L));

        assertEquals(HttpStatus.NOT_FOUND, resposta.getStatusCode());
    }
}
