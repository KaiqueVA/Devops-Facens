package br.facens.gamificacao.treinamento.adapter.web;

import br.facens.gamificacao.treinamento.adapter.web.dto.SolicitarTreinamentoRequest;
import br.facens.gamificacao.treinamento.adapter.web.dto.TreinamentoResponse;
import br.facens.gamificacao.treinamento.application.SolicitacaoDeTreinamentoService;
import br.facens.gamificacao.treinamento.application.TreinamentoNaoEncontradoException;
import br.facens.gamificacao.treinamento.domain.TreinamentoInvalidoException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Treinamento", description = "RF05/RNF02 acompanhamento de treino de modelos (ml-service, via fila)")
public class TreinamentoController {

    private final SolicitacaoDeTreinamentoService service;

    public TreinamentoController(SolicitacaoDeTreinamentoService service) {
        this.service = service;
    }

    @PostMapping("/api/treinamentos")
    @Operation(summary = "Solicita o treino de um modelo. Responde 202 de imediato: o pedido e "
            + "publicado na fila e aceito mesmo com o ml-service fora do ar (RNF02)")
    public ResponseEntity<TreinamentoResponse> solicitar(@RequestBody SolicitarTreinamentoRequest request) {
        if (request == null || request.modelo() == null || request.modelo().isBlank()) {
            throw new TreinamentoInvalidoException("modelo e obrigatorio");
        }
        var salvo = service.solicitar(request.modelo());
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(TreinamentoResponse.de(salvo));
    }

    @GetMapping("/api/treinamentos")
    @Operation(summary = "Lista as solicitacoes de treino")
    public List<TreinamentoResponse> listar() {
        return service.listar().stream().map(TreinamentoResponse::de).toList();
    }

    @GetMapping("/api/treinamentos/{id}")
    @Operation(summary = "Consulta o andamento de uma solicitacao de treino (RF05)")
    public TreinamentoResponse consultar(@PathVariable Long id) {
        return TreinamentoResponse.de(service.consultar(id));
    }

    @ExceptionHandler(TreinamentoInvalidoException.class)
    public ResponseEntity<Map<String, String>> invalido(TreinamentoInvalidoException e) {
        return ResponseEntity.badRequest().body(Map.of("erro", e.getMessage()));
    }

    @ExceptionHandler(TreinamentoNaoEncontradoException.class)
    public ResponseEntity<Map<String, String>> naoEncontrado(TreinamentoNaoEncontradoException e) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("erro", e.getMessage()));
    }
}
