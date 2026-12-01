package br.facens.gamificacao.agente.adaptador.web;

import br.facens.gamificacao.agente.aplicacao.AgenteDeOrientacao;
import br.facens.gamificacao.agente.aplicacao.Auditoria;
import br.facens.gamificacao.agente.aplicacao.PropostaService;
import br.facens.gamificacao.agente.dominio.Papel;
import br.facens.gamificacao.agente.dominio.Proposta;
import br.facens.gamificacao.agente.dominio.PropostaJaDecididaException;
import br.facens.gamificacao.agente.dominio.PropostaNaoEncontradaException;
import br.facens.gamificacao.agente.dominio.RegistroDeAuditoria;
import br.facens.gamificacao.agente.dominio.Sessao;
import br.facens.gamificacao.agente.ferramentas.CatalogoDeFerramentas;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * API do agente (atras do gateway em {@code /api/agentes/**}). A identidade vem do gateway:
 * {@code X-Usuario-Id}, {@code X-Usuario-Papel} e o proprio {@code Authorization: Bearer}.
 */
@RestController
@RequestMapping("/api/agentes")
class AgenteController {

    static final int TAMANHO_MAXIMO_MENSAGEM = 1000;

    private final AgenteDeOrientacao agente;
    private final PropostaService propostas;
    private final Auditoria auditoria;
    private final CatalogoDeFerramentas catalogo;

    AgenteController(AgenteDeOrientacao agente, PropostaService propostas, Auditoria auditoria,
                     CatalogoDeFerramentas catalogo) {
        this.agente = agente;
        this.propostas = propostas;
        this.auditoria = auditoria;
        this.catalogo = catalogo;
    }

    @PostMapping("/conversas")
    ResponseEntity<?> conversar(@RequestHeader HttpHeaders cabecalhos, @RequestBody(required = false) MensagemRequest req) {
        Sessao sessao = sessao(cabecalhos);
        if (req == null || req.mensagem() == null || req.mensagem().isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("erro", "mensagem e obrigatoria"));
        }
        if (req.mensagem().length() > TAMANHO_MAXIMO_MENSAGEM) {
            return ResponseEntity.badRequest().body(Map.of("erro", "mensagem acima de " + TAMANHO_MAXIMO_MENSAGEM + " caracteres"));
        }
        AgenteDeOrientacao.Resposta r = agente.conversar(sessao, req.mensagem());
        return ResponseEntity.ok(new ConversaResponse(r.texto(), r.llm(), r.ferramentasUsadas(),
                r.propostas().stream().map(PropostaResponse::de).toList()));
    }

    @GetMapping("/propostas")
    List<PropostaResponse> listar(@RequestHeader HttpHeaders cabecalhos) {
        return propostas.doUsuario(sessao(cabecalhos)).stream().map(PropostaResponse::de).toList();
    }

    @PostMapping("/propostas/{id}/aprovar")
    PropostaResponse aprovar(@RequestHeader HttpHeaders cabecalhos, @PathVariable long id) {
        return PropostaResponse.de(propostas.aprovar(id, sessao(cabecalhos)));
    }

    @PostMapping("/propostas/{id}/recusar")
    PropostaResponse recusar(@RequestHeader HttpHeaders cabecalhos, @PathVariable long id) {
        return PropostaResponse.de(propostas.recusar(id, sessao(cabecalhos)));
    }

    @GetMapping("/auditoria")
    List<RegistroDeAuditoria> auditoria(@RequestHeader HttpHeaders cabecalhos) {
        return auditoria.visiveisPara(sessao(cabecalhos));
    }

    @GetMapping("/ferramentas")
    Map<String, Object> ferramentas(@RequestHeader HttpHeaders cabecalhos) {
        Sessao sessao = sessao(cabecalhos);
        return Map.of(
                "papel", sessao.papel(),
                "llm", agente.modo().name().toLowerCase(),
                "ferramentas", catalogo.paraPapel(sessao.papel()).stream()
                        .map(f -> Map.of("nome", f.getToolDefinition().name(),
                                "descricao", f.getToolDefinition().description()))
                        .toList());
    }

    // ------------------------------------------------------------------ identidade

    static Sessao sessao(HttpHeaders h) {
        String id = h.getFirst("X-Usuario-Id");
        String papel = h.getFirst("X-Usuario-Papel");
        String autorizacao = h.getFirst(HttpHeaders.AUTHORIZATION);
        if (id == null || papel == null || autorizacao == null || !autorizacao.startsWith("Bearer ")) {
            throw new SemIdentidadeException();
        }
        try {
            return new Sessao(Long.valueOf(id.strip()), Papel.valueOf(papel.strip()),
                    autorizacao.substring("Bearer ".length()).strip());
        } catch (IllegalArgumentException e) {
            throw new SemIdentidadeException();
        }
    }

    static class SemIdentidadeException extends RuntimeException {
    }

    @ExceptionHandler(SemIdentidadeException.class)
    ResponseEntity<Map<String, String>> semIdentidade() {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(Map.of("erro", "acesse pelo gateway com um token valido"));
    }

    @ExceptionHandler(PropostaNaoEncontradaException.class)
    ResponseEntity<Map<String, String>> naoEncontrada(PropostaNaoEncontradaException e) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("erro", e.getMessage()));
    }

    @ExceptionHandler(PropostaJaDecididaException.class)
    ResponseEntity<Map<String, String>> jaDecidida(PropostaJaDecididaException e) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("erro", e.getMessage()));
    }

    // ------------------------------------------------------------------ DTOs

    record MensagemRequest(String mensagem) {
    }

    record ConversaResponse(String resposta, String llm, List<String> ferramentasUsadas,
                            List<PropostaResponse> propostas) {
    }

    record PropostaResponse(long id, String acao, String descricao, Map<String, Object> parametros, String status,
                            Instant criadaEm, Instant decididaEm, String resultado) {
        static PropostaResponse de(Proposta p) {
            String resultado = p.resultado();
            if (resultado != null && resultado.length() > 300) {
                resultado = resultado.substring(0, 300) + "...";
            }
            return new PropostaResponse(p.id(), p.acao().name(), p.descricao(), p.parametros(), p.status().name(),
                    p.criadaEm(), p.decididaEm(), resultado);
        }
    }
}
