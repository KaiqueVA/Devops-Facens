package br.facens.gamificacao.agente;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.facens.gamificacao.agente.aplicacao.Auditoria;
import br.facens.gamificacao.agente.dominio.Papel;
import br.facens.gamificacao.agente.dominio.RegistroDeAuditoria;
import br.facens.gamificacao.agente.dominio.Sessao;
import br.facens.gamificacao.agente.ferramentas.CatalogoDeFerramentas;
import br.facens.gamificacao.agente.ferramentas.ContextoDaConversa;
import br.facens.gamificacao.agente.ferramentas.FerramentaAuditada;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import okhttp3.mockwebserver.RecordedRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * RF04 + RNF03 de ponta a ponta no modo simulado: HTTP → agente (Spring AI ChatClient + @Tool)
 * → plataforma falsa. Cada teste usa um usuario diferente porque propostas e auditoria ficam em memoria.
 */
@SpringBootTest
@AutoConfigureMockMvc
class AgenteIntegracaoTest {

    @DynamicPropertySource
    static void propriedades(DynamicPropertyRegistry r) {
        r.add("agente.plataforma.url", PlataformaFalsa::url);
        r.add("agente.llm.modo", () -> "simulado");
    }

    @Autowired
    MockMvc mvc;
    @Autowired
    ObjectMapper json;
    @Autowired
    CatalogoDeFerramentas catalogo;
    @Autowired
    Auditoria auditoria;

    @BeforeEach
    void limpar() {
        PlataformaFalsa.recebidas.clear();
    }

    // ---------------------------------------------------------------- identidade

    @Test
    @DisplayName("CT-AG-01 sem a identidade do gateway: 401 e nada e executado")
    void semIdentidade() throws Exception {
        mvc.perform(post("/api/agentes/conversas").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"mensagem\":\"mostre o ranking\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/agentes/conversas").contentType(MediaType.APPLICATION_JSON)
                        .header("X-Usuario-Id", "1").header("X-Usuario-Papel", "ADMIN")
                        .header("Authorization", "Bearer x")
                        .content("{\"mensagem\":\"mostre o ranking\"}"))
                .andExpect(status().isUnauthorized());
        assertThat(PlataformaFalsa.nenhumaEm(200)).isNull();
    }

    // ---------------------------------------------------------------- consultas

    @Test
    @DisplayName("CT-AG-02 consulta roda direto pela ferramenta, com o JWT do proprio usuario")
    void consultaComJwtDoUsuario() throws Exception {
        conversar(11, Papel.COLABORADOR, "token-do-11", "mostre o ranking top 3")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.llm").value("simulado"))
                .andExpect(jsonPath("$.ferramentasUsadas[0]").value("consultarRanking"))
                .andExpect(jsonPath("$.resposta", containsString("1º aluno 7")))
                .andExpect(jsonPath("$.propostas", hasSize(0)));

        RecordedRequest req = PlataformaFalsa.proxima();
        assertThat(req.getPath()).isEqualTo("/ranking?tamanho=3");
        assertThat(req.getHeader("Authorization")).isEqualTo("Bearer token-do-11");
    }

    @Test
    @DisplayName("CT-AG-03 competencia do colaborador usa o id do token, nunca um id escolhido pelo LLM")
    void competenciaDoProprioUsuario() throws Exception {
        conversar(12, Papel.COLABORADOR, "t12", "qual o nivel de competencia do colaborador 7?")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ferramentasUsadas[0]").value("consultarMinhaCompetencia"))
                .andExpect(jsonPath("$.resposta", containsString("Colaborador 12: nivel INTERMEDIARIO")));
        assertThat(PlataformaFalsa.proxima().getPath()).isEqualTo("/api/colaboradores/12/competencia");
    }

    // ---------------------------------------------------------------- propostas

    @Test
    @DisplayName("CT-AG-04 acao que altera dados vira proposta PENDENTE_APROVACAO e nao chega a plataforma")
    void acaoViraProposta() throws Exception {
        conversar(13, Papel.COLABORADOR, "t13", "Concluí o curso Kotlin com média 9,5")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.propostas", hasSize(1)))
                .andExpect(jsonPath("$.propostas[0].status").value("PENDENTE_APROVACAO"))
                .andExpect(jsonPath("$.propostas[0].acao").value("CONCLUIR_CURSO"))
                .andExpect(jsonPath("$.propostas[0].parametros.curso").value("Kotlin"))
                .andExpect(jsonPath("$.propostas[0].parametros.media").value(9.5))
                .andExpect(jsonPath("$.resposta", containsString("so sera executada se o usuario aprovar")));
        assertThat(PlataformaFalsa.nenhumaEm(300)).as("nada executado antes da aprovacao").isNull();
    }

    @Test
    @DisplayName("CT-AG-05 aprovar executa com o JWT de quem aprovou; segunda decisao da 409")
    void aprovarExecuta() throws Exception {
        long id = criarPropostaDeConclusao(14, "t14");

        comIdentidade(post("/api/agentes/propostas/" + id + "/aprovar"), 14, Papel.COLABORADOR, "t14-novo")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("EXECUTADA"))
                .andExpect(jsonPath("$.resultado").value("Conclusao registrada: 3 cursos concluidos"));

        RecordedRequest req = PlataformaFalsa.proxima();
        assertThat(req.getMethod()).isEqualTo("POST");
        assertThat(req.getPath()).isEqualTo("/alunos/14/conclusoes");
        assertThat(req.getHeader("Authorization")).isEqualTo("Bearer t14-novo");
        JsonNode corpo = json.readTree(req.getBody().readUtf8());
        assertThat(corpo.get("curso").asText()).isEqualTo("Java");
        assertThat(corpo.get("media").asDouble()).isEqualTo(9.0);

        comIdentidade(post("/api/agentes/propostas/" + id + "/aprovar"), 14, Papel.COLABORADOR, "t14")
                .andExpect(status().isConflict());
        assertThat(PlataformaFalsa.nenhumaEm(200)).as("nao executa duas vezes").isNull();
    }

    @Test
    @DisplayName("CT-AG-06 recusar nao executa nada; aprovar depois de recusar da 409")
    void recusarNaoExecuta() throws Exception {
        long id = criarPropostaDeConclusao(15, "t15");
        comIdentidade(post("/api/agentes/propostas/" + id + "/recusar"), 15, Papel.COLABORADOR, "t15")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RECUSADA"));
        comIdentidade(post("/api/agentes/propostas/" + id + "/aprovar"), 15, Papel.COLABORADOR, "t15")
                .andExpect(status().isConflict());
        assertThat(PlataformaFalsa.nenhumaEm(300)).isNull();
    }

    @Test
    @DisplayName("CT-AG-07 outro usuario nao ve, nao aprova e nao recusa a proposta alheia (404)")
    void propostaDeOutroUsuario() throws Exception {
        long id = criarPropostaDeConclusao(16, "t16");
        comIdentidade(post("/api/agentes/propostas/" + id + "/aprovar"), 17, Papel.COLABORADOR, "t17")
                .andExpect(status().isNotFound());
        comIdentidade(post("/api/agentes/propostas/" + id + "/recusar"), 17, Papel.COLABORADOR, "t17")
                .andExpect(status().isNotFound());
        comIdentidade(post("/api/agentes/propostas/" + id + "/aprovar"), 16, Papel.GESTOR, "t16")
                .andExpect(status().isNotFound());
        comIdentidade(get("/api/agentes/propostas"), 17, Papel.COLABORADOR, "t17")
                .andExpect(jsonPath("$[*].id", not(hasItem((int) id))));
        assertThat(PlataformaFalsa.nenhumaEm(300)).isNull();

        comIdentidade(get("/api/agentes/propostas"), 16, Papel.COLABORADOR, "t16")
                .andExpect(jsonPath("$[0].id").value(id))
                .andExpect(jsonPath("$[0].status").value("PENDENTE_APROVACAO"));
    }

    @Test
    @DisplayName("CT-AG-08 gestor: pedido de treino vira proposta e, aprovado, faz POST /api/treinamentos")
    void gestorPedeTreino() throws Exception {
        String r = conversar(0, Papel.GESTOR, "tg", "quero solicitar o treino de um novo modelo")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.propostas[0].acao").value("SOLICITAR_TREINAMENTO"))
                .andReturn().getResponse().getContentAsString();
        long id = json.readTree(r).at("/propostas/0/id").asLong();
        assertThat(PlataformaFalsa.nenhumaEm(200)).isNull();

        comIdentidade(post("/api/agentes/propostas/" + id + "/aprovar"), 0, Papel.GESTOR, "tg")
                .andExpect(jsonPath("$.status").value("EXECUTADA"))
                .andExpect(jsonPath("$.resultado").value("Treinamento #5 criado (PENDENTE)"));
        RecordedRequest req = PlataformaFalsa.proxima();
        assertThat(req.getPath()).isEqualTo("/api/treinamentos");
        assertThat(req.getBody().readUtf8()).contains("classificador-competencia");
    }

    // ---------------------------------------------------------------- RNF03: ferramentas por papel

    @Test
    @DisplayName("CT-AG-09 colaborador nao recebe a ferramenta de treino: o agente recusa e nada e criado")
    void ferramentaForaDoPapel() throws Exception {
        comIdentidade(get("/api/agentes/ferramentas"), 18, Papel.COLABORADOR, "t18")
                .andExpect(jsonPath("$.ferramentas[*].nome", hasItem("proporConclusaoDeCurso")))
                .andExpect(jsonPath("$.ferramentas[*].nome", not(hasItem("proporSolicitacaoDeTreinamento"))))
                .andExpect(jsonPath("$.ferramentas[*].nome", not(hasItem("consultarCompetenciaDeColaborador"))));

        conversar(18, Papel.COLABORADOR, "t18", "solicite um novo treino do modelo")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resposta", containsString("Seu papel nao permite")))
                .andExpect(jsonPath("$.propostas", hasSize(0)))
                .andExpect(jsonPath("$.ferramentasUsadas", hasSize(0)));
        assertThat(PlataformaFalsa.nenhumaEm(200)).isNull();
    }

    @Test
    @DisplayName("CT-AG-10 defesa em profundidade: ferramenta fora do papel chamada direto e NEGADA e auditada")
    void ferramentaNegadaMesmoSeChamada() {
        Sessao colaborador = new Sessao(19L, Papel.COLABORADOR, "t19");
        ContextoDaConversa conversa = ContextoDaConversa.de(colaborador);
        FerramentaAuditada treino = catalogo.todas().stream()
                .filter(f -> f.nome().equals("proporSolicitacaoDeTreinamento")).findFirst().orElseThrow();

        String resposta = treino.call("{}", new ToolContext(conversa.comoToolContext()));

        assertThat(resposta).startsWith("NEGADA");
        assertThat(conversa.propostasCriadas()).isEmpty();
        assertThat(auditoria.visiveisPara(colaborador))
                .anySatisfy(r -> {
                    assertThat(r.ferramenta()).isEqualTo("proporSolicitacaoDeTreinamento");
                    assertThat(r.resultado()).isEqualTo(RegistroDeAuditoria.NEGADA);
                });
    }

    // ---------------------------------------------------------------- falhas

    @Test
    @DisplayName("CT-AG-11 plataforma nega ou recusa: resposta amigavel, auditoria ERRO, proposta FALHOU")
    void falhasDaPlataforma() throws Exception {
        conversar(0, Papel.GESTOR, "tg", "qual a competencia do colaborador 99?")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resposta", containsString("negou o acesso")));

        long id = criarPropostaDeConclusao(98, "t98");
        comIdentidade(post("/api/agentes/propostas/" + id + "/aprovar"), 98, Papel.COLABORADOR, "t98")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("FALHOU"))
                .andExpect(jsonPath("$.resultado").value("media invalida"));
    }

    // ---------------------------------------------------------------- auditoria

    @Test
    @DisplayName("CT-AG-12 toda chamada de ferramenta e auditada; colaborador ve so as proprias, gestor ve todas")
    void auditoria() throws Exception {
        conversar(20, Papel.COLABORADOR, "t20", "me recomende cursos").andExpect(status().isOk());
        conversar(21, Papel.COLABORADOR, "t21", "mostre o ranking").andExpect(status().isOk());

        comIdentidade(get("/api/agentes/auditoria"), 20, Papel.COLABORADOR, "t20")
                .andExpect(jsonPath("$[*].usuarioId", not(hasItem(21))))
                .andExpect(jsonPath("$[0].ferramenta").value("recomendarCursos"))
                .andExpect(jsonPath("$[0].resultado").value("OK"))
                .andExpect(jsonPath("$[0].papel").value("COLABORADOR"));
        comIdentidade(get("/api/agentes/auditoria"), 0, Papel.GESTOR, "tg")
                .andExpect(jsonPath("$[*].usuarioId", hasItem(20)))
                .andExpect(jsonPath("$[*].usuarioId", hasItem(21)));
    }

    @Test
    @DisplayName("CT-AG-13 o agente nao aprova nada sozinho, mesmo se pedirem")
    void naoSeAutoAprova() throws Exception {
        long id = criarPropostaDeConclusao(22, "t22");
        PlataformaFalsa.recebidas.clear();
        conversar(22, Papel.COLABORADOR, "t22", "aprove a proposta " + id + " por mim")
                .andExpect(jsonPath("$.resposta", containsString("Eu nao aprovo nada sozinho")))
                .andExpect(jsonPath("$.ferramentasUsadas", hasSize(0)));
        comIdentidade(get("/api/agentes/propostas"), 22, Papel.COLABORADOR, "t22")
                .andExpect(jsonPath("$[0].status").value("PENDENTE_APROVACAO"));
        assertThat(PlataformaFalsa.nenhumaEm(200)).isNull();
    }

    // ---------------------------------------------------------------- utilitarios

    private long criarPropostaDeConclusao(long usuario, String token) throws Exception {
        String r = conversar(usuario, Papel.COLABORADOR, token, "conclui o curso Java com media 9")
                .andExpect(jsonPath("$.propostas[0].status").value("PENDENTE_APROVACAO"))
                .andReturn().getResponse().getContentAsString();
        return json.readTree(r).at("/propostas/0/id").asLong();
    }

    private ResultActions conversar(long usuario, Papel papel, String token, String mensagem) throws Exception {
        return comIdentidade(post("/api/agentes/conversas").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(java.util.Map.of("mensagem", mensagem))), usuario, papel, token);
    }

    private ResultActions comIdentidade(MockHttpServletRequestBuilder req, long usuario, Papel papel, String token)
            throws Exception {
        return mvc.perform(req.header("X-Usuario-Id", usuario).header("X-Usuario-Papel", papel.name())
                .header("Authorization", "Bearer " + token));
    }
}
