package br.facens.gamificacao.competencia.adapter.web;

import br.facens.gamificacao.competencia.adapter.web.dto.ClassificacaoResponse;
import br.facens.gamificacao.competencia.adapter.web.dto.ClassificarRequest;
import br.facens.gamificacao.competencia.application.ClassificacaoIndisponivelException;
import br.facens.gamificacao.competencia.application.ClassificacaoService;
import br.facens.gamificacao.competencia.application.ColaboradorNaoEncontradoException;
import br.facens.gamificacao.competencia.application.ResultadoDaClassificacao;
import br.facens.gamificacao.competencia.domain.Avaliacao;
import br.facens.gamificacao.competencia.domain.AvaliacaoInvalidaException;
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
@Tag(name = "Competencia", description = "RF02 classificacao de nivel de competencia por ML (ml-service)")
public class CompetenciaController {

    private final ClassificacaoService service;

    public CompetenciaController(ClassificacaoService service) {
        this.service = service;
    }

    @PostMapping("/api/competencias/classificacoes")
    @Operation(summary = "Classifica o nivel do colaborador pelas avaliacoes. 201 = nova (ML); "
            + "200 com degradado=true = ML fora, devolve a ultima; 503 = ML fora e sem historico")
    public ResponseEntity<ClassificacaoResponse> classificar(@RequestBody ClassificarRequest request) {
        if (request == null || request.colaboradorId() == null) {
            throw new AvaliacaoInvalidaException("colaboradorId e obrigatorio");
        }
        List<Avaliacao> avaliacoes = request.avaliacoes() == null ? List.of() : request.avaliacoes().stream()
                .map(a -> new Avaliacao(a.competencia(), valor(a.acertos(), "acertos"), valor(a.total(), "total")))
                .toList();
        ResultadoDaClassificacao r = service.classificar(request.colaboradorId(), avaliacoes,
                request.cursosConcluidos());
        HttpStatus status = r.degradado() ? HttpStatus.OK : HttpStatus.CREATED;
        return ResponseEntity.status(status).body(ClassificacaoResponse.de(r));
    }

    @GetMapping("/api/colaboradores/{id}/competencia")
    @Operation(summary = "Ultima classificacao registrada do colaborador (404 se ainda nao foi classificado)")
    public ResponseEntity<?> ultima(@PathVariable Long id) {
        return service.ultimaDo(id)
                .<ResponseEntity<?>>map(c -> ResponseEntity.ok(ClassificacaoResponse.registrada(c)))
                .orElseGet(() -> ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(Map.of("erro", "Colaborador " + id + " ainda nao foi classificado")));
    }

    private static int valor(Integer v, String campo) {
        if (v == null) {
            throw new AvaliacaoInvalidaException(campo + " e obrigatorio em cada avaliacao");
        }
        return v;
    }

    @ExceptionHandler(AvaliacaoInvalidaException.class)
    public ResponseEntity<Map<String, String>> invalida(AvaliacaoInvalidaException e) {
        return ResponseEntity.badRequest().body(Map.of("erro", e.getMessage()));
    }

    @ExceptionHandler(ColaboradorNaoEncontradoException.class)
    public ResponseEntity<Map<String, String>> naoEncontrado(ColaboradorNaoEncontradoException e) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("erro", e.getMessage()));
    }

    @ExceptionHandler(ClassificacaoIndisponivelException.class)
    public ResponseEntity<Map<String, String>> indisponivel(ClassificacaoIndisponivelException e) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .header("Retry-After", "30")
                .body(Map.of("erro", e.getMessage()));
    }
}
