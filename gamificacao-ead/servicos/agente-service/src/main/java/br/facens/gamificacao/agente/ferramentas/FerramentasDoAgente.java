package br.facens.gamificacao.agente.ferramentas;

import br.facens.gamificacao.agente.aplicacao.PropostaService;
import br.facens.gamificacao.agente.aplicacao.porta.PlataformaGamificacao;
import br.facens.gamificacao.agente.dominio.Proposta;
import br.facens.gamificacao.agente.dominio.Sessao;
import br.facens.gamificacao.agente.dominio.TipoDeAcao;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Locale;
import java.util.Map;
import java.util.StringJoiner;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

/**
 * Ferramentas do agente de orientacao (RF04).
 *
 * <ul>
 *   <li>Consultas rodam direto, sempre com o JWT do usuario e o {@code usuarioId} do token
 *       (o agente nao recebe "id de outra pessoa" do colaborador).</li>
 *   <li>Acoes que alteram dados ({@code propor*}) so criam uma proposta PENDENTE_APROVACAO.</li>
 * </ul>
 * Quem pode usar cada ferramenta esta em {@code agente.ferramentas} (PoliticaDeFerramentas).
 */
@Component
public class FerramentasDoAgente {

    private final PlataformaGamificacao plataforma;
    private final PropostaService propostas;
    private final ObjectMapper json;

    public FerramentasDoAgente(PlataformaGamificacao plataforma, PropostaService propostas, ObjectMapper json) {
        this.plataforma = plataforma;
        this.propostas = propostas;
        this.json = json;
    }

    // ------------------------------------------------------------------ consultas

    @Tool(description = "Consulta o ranking de alunos da plataforma (posicao, cursos conquistados e moedas).")
    public String consultarRanking(
            @ToolParam(description = "Quantas posicoes trazer, de 1 a 10", required = false) Integer tamanho,
            ToolContext contexto) {
        int n = tamanho == null ? 5 : Math.max(1, Math.min(10, tamanho));
        JsonNode lista = ler(plataforma.get("/ranking?tamanho=" + n, sessao(contexto)));
        if (lista.isEmpty()) {
            return "O ranking ainda esta vazio.";
        }
        StringJoiner linhas = new StringJoiner("\n", "Ranking (top " + n + "):\n", "");
        lista.forEach(p -> linhas.add(String.format(Locale.ROOT, "%dº aluno %d (%s): %d cursos conquistados, %d moedas",
                p.path("posicao").asInt(), p.path("alunoId").asLong(), p.path("email").asText(),
                p.path("cursosConquistados").asInt(), p.path("moedas").asInt())));
        return linhas.toString();
    }

    @Tool(description = "Consulta a ultima classificacao de nivel de competencia (RF02) do proprio usuario.")
    public String consultarMinhaCompetencia(ToolContext contexto) {
        Sessao s = sessao(contexto);
        return descreverCompetencia(plataforma.get("/api/colaboradores/" + s.usuarioId() + "/competencia", s));
    }

    @Tool(description = "Consulta a ultima classificacao de competencia de um colaborador especifico (uso do gestor).")
    public String consultarCompetenciaDeColaborador(
            @ToolParam(description = "Id do colaborador") Long colaboradorId, ToolContext contexto) {
        return descreverCompetencia(plataforma.get("/api/colaboradores/" + colaboradorId + "/competencia",
                sessao(contexto)));
    }

    @Tool(description = "Recomenda os proximos cursos para o proprio usuario, com base no historico dele.")
    public String recomendarCursos(ToolContext contexto) {
        Sessao s = sessao(contexto);
        JsonNode r = ler(plataforma.get("/alunos/" + s.usuarioId() + "/recomendacoes", s));
        StringJoiner linhas = new StringJoiner("\n", "Cursos recomendados"
                + (r.path("degradado").asBoolean() ? " (catalogo padrao, a IA estava indisponivel)" : "") + ":\n", "");
        r.path("cursos").forEach(c -> linhas.add("- " + c.path("titulo").asText(c.path("curso").asText())
                + (c.hasNonNull("motivo") ? ": " + c.path("motivo").asText() : "")));
        return linhas.toString();
    }

    @Tool(description = "Lista as solicitacoes de treino do modelo de classificacao e o status de cada uma (RF05).")
    public String consultarTreinamentos(ToolContext contexto) {
        JsonNode lista = ler(plataforma.get("/api/treinamentos", sessao(contexto)));
        if (lista.isEmpty()) {
            return "Nenhum treinamento foi solicitado ainda.";
        }
        StringJoiner linhas = new StringJoiner("\n", "Treinamentos:\n", "");
        lista.forEach(t -> linhas.add(String.format(Locale.ROOT, "#%d %s: %s%s",
                t.path("id").asLong(), t.path("modelo").asText(), t.path("status").asText(),
                t.hasNonNull("modeloVersao")
                        ? String.format(Locale.ROOT, " (versao %s, acuracia %.2f)",
                                t.path("modeloVersao").asText(), t.path("acuracia").asDouble())
                        : "")));
        return linhas.toString();
    }

    // ------------------------------------------------------------------ acoes (viram proposta)

    @Tool(description = "Propoe registrar a conclusao de um curso do proprio usuario. NAO executa: cria uma "
            + "proposta que o usuario precisa aprovar.")
    public String proporConclusaoDeCurso(
            @ToolParam(description = "Nome do curso concluido") String curso,
            @ToolParam(description = "Media final, de 0 a 10") Double media,
            ToolContext contexto) {
        if (curso == null || curso.isBlank() || media == null || media < 0 || media > 10) {
            return "Para propor a conclusao preciso do nome do curso e da media (0 a 10).";
        }
        String descricao = String.format(Locale.ROOT, "Registrar a conclusao do curso \"%s\" com media %.1f",
                curso.strip(), media);
        return criarProposta(contexto, TipoDeAcao.CONCLUIR_CURSO, Map.of("curso", curso.strip(), "media", media),
                descricao);
    }

    @Tool(description = "Propoe pedir o treino de um novo modelo de classificacao de competencia (RF05). NAO "
            + "executa: cria uma proposta que o usuario precisa aprovar.")
    public String proporSolicitacaoDeTreinamento(ToolContext contexto) {
        return criarProposta(contexto, TipoDeAcao.SOLICITAR_TREINAMENTO,
                Map.of("modelo", "classificador-competencia"),
                "Solicitar o treino de um novo modelo classificador-competencia");
    }

    // ------------------------------------------------------------------ apoio

    private String criarProposta(ToolContext contexto, TipoDeAcao acao, Map<String, Object> parametros,
                                 String descricao) {
        ContextoDaConversa conversa = ContextoDaConversa.de(contexto);
        Proposta p = propostas.criar(conversa.sessao(), acao, parametros, descricao);
        conversa.propostasCriadas().add(p);
        return "Proposta #" + p.id() + " criada: " + descricao
                + ". Ela so sera executada se o usuario aprovar no cartao da proposta.";
    }

    private String descreverCompetencia(String corpo) {
        JsonNode c = ler(corpo);
        return String.format(Locale.ROOT, "Colaborador %d: nivel %s (confianca %.0f%%, modelo %s)%s",
                c.path("colaboradorId").asLong(), c.path("nivel").asText(), c.path("confianca").asDouble() * 100,
                c.path("modeloVersao").asText(),
                c.path("degradado").asBoolean() ? ", ultima classificacao registrada (ML indisponivel)" : "");
    }

    private static Sessao sessao(ToolContext contexto) {
        return ContextoDaConversa.de(contexto).sessao();
    }

    private JsonNode ler(String corpo) {
        try {
            return json.readTree(corpo == null || corpo.isBlank() ? "{}" : corpo);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("resposta da plataforma nao e JSON", e);
        }
    }
}
