package br.facens.gamificacao.agente.aplicacao;

import br.facens.gamificacao.agente.aplicacao.porta.PlataformaGamificacao;
import br.facens.gamificacao.agente.dominio.Proposta;
import br.facens.gamificacao.agente.dominio.PropostaNaoEncontradaException;
import br.facens.gamificacao.agente.dominio.RegistroDeAuditoria;
import br.facens.gamificacao.agente.dominio.Sessao;
import br.facens.gamificacao.agente.dominio.StatusProposta;
import br.facens.gamificacao.agente.dominio.TipoDeAcao;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Clock;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.stereotype.Service;

/**
 * RF04: o agente so cria propostas; a execucao acontece aqui, quando o dono aprova pela API.
 * Nao existe ferramenta de aprovar: o LLM nao tem como se autorizar.
 */
@Service
public class PropostaService {

    static final String MODELO_PADRAO = "classificador-competencia";

    private final Map<Long, Proposta> propostas = new ConcurrentHashMap<>();
    private final AtomicLong ids = new AtomicLong();
    private final PlataformaGamificacao plataforma;
    private final Auditoria auditoria;
    private final MeterRegistry metricas;
    private final Clock relogio;
    private final ObjectMapper json;

    public PropostaService(PlataformaGamificacao plataforma, Auditoria auditoria, MeterRegistry metricas,
                           Clock relogio, ObjectMapper json) {
        this.plataforma = plataforma;
        this.auditoria = auditoria;
        this.metricas = metricas;
        this.relogio = relogio;
        this.json = json;
    }

    public Proposta criar(Sessao autor, TipoDeAcao acao, Map<String, Object> parametros, String descricao) {
        Proposta p = new Proposta(ids.incrementAndGet(), autor, acao, parametros, descricao, relogio.instant());
        propostas.put(p.id(), p);
        contar(StatusProposta.PENDENTE_APROVACAO);
        return p;
    }

    public List<Proposta> doUsuario(Sessao sessao) {
        return propostas.values().stream()
                .filter(p -> p.pertenceA(sessao))
                .sorted(Comparator.comparingLong(Proposta::id).reversed())
                .toList();
    }

    /** Executa a acao com o JWT de quem aprovou (o token atual, nunca um guardado). */
    public Proposta aprovar(long id, Sessao sessao) {
        Proposta p = buscar(id);
        p.aprovar(sessao, relogio.instant());
        long inicio = System.nanoTime();
        String ferramenta = "aprovacao:" + p.acao().name();
        try {
            String resposta = executar(p, sessao);
            p.registrarExecucao(true, resumir(p.acao(), resposta));
            auditoria.registrar(sessao, ferramenta, "{\"propostaId\":" + id + "}", RegistroDeAuditoria.OK, ms(inicio));
        } catch (PlataformaGamificacao.PlataformaRecusouException | PlataformaGamificacao.PlataformaIndisponivelException e) {
            p.registrarExecucao(false, e.getMessage());
            auditoria.registrar(sessao, ferramenta, "{\"propostaId\":" + id + "}", RegistroDeAuditoria.ERRO, ms(inicio));
        }
        contar(p.status());
        return p;
    }

    public Proposta recusar(long id, Sessao sessao) {
        Proposta p = buscar(id);
        p.recusar(sessao, relogio.instant());
        auditoria.registrar(sessao, "recusa:" + p.acao().name(), "{\"propostaId\":" + id + "}",
                RegistroDeAuditoria.OK, 0);
        contar(StatusProposta.RECUSADA);
        return p;
    }

    private String executar(Proposta p, Sessao sessao) {
        return switch (p.acao()) {
            case SOLICITAR_TREINAMENTO -> plataforma.post("/api/treinamentos",
                    Map.of("modelo", p.parametros().getOrDefault("modelo", MODELO_PADRAO)), sessao);
            case CONCLUIR_CURSO -> plataforma.post("/alunos/" + p.usuarioId() + "/conclusoes",
                    Map.of("curso", p.parametros().get("curso"), "media", p.parametros().get("media")), sessao);
        };
    }

    /** Resultado curto para o cartao: nunca o corpo inteiro da plataforma (que traz e-mail, etc.). */
    private String resumir(TipoDeAcao acao, String corpo) {
        try {
            JsonNode r = json.readTree(corpo == null ? "{}" : corpo);
            return switch (acao) {
                case SOLICITAR_TREINAMENTO -> "Treinamento #" + r.path("id").asText("?") + " criado ("
                        + r.path("status").asText("?") + ")";
                case CONCLUIR_CURSO -> "Conclusao registrada: " + r.path("cursosConcluidos").asText("?")
                        + " cursos concluidos";
            };
        } catch (JsonProcessingException e) {
            return "executada";
        }
    }

    private Proposta buscar(long id) {
        Proposta p = propostas.get(id);
        if (p == null) {
            throw new PropostaNaoEncontradaException(id);
        }
        return p;
    }

    private void contar(StatusProposta status) {
        metricas.counter("agente_propostas", "status", status.name()).increment();
    }

    private static long ms(long inicio) {
        return (System.nanoTime() - inicio) / 1_000_000;
    }
}
