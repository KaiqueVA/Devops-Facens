package br.facens.gamificacao.agente;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import okhttp3.mockwebserver.Dispatcher;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Modo ollama: um Ollama falso fala o protocolo /api/chat. Prova que o caminho do LLM real
 * (OllamaChatModel do Spring AI) executa as mesmas ferramentas auditadas, e que o fallback funciona.
 */
@SpringBootTest
@AutoConfigureMockMvc
class OllamaIntegracaoTest {

    static final MockWebServer ollama = new MockWebServer();
    static final BlockingQueue<String> pedidosAoLlm = new LinkedBlockingQueue<>();
    static final AtomicBoolean ollamaFora = new AtomicBoolean(false);

    static {
        ollama.setDispatcher(new Dispatcher() {
            @Override
            public MockResponse dispatch(RecordedRequest req) {
                String corpo = req.getBody().readUtf8();
                pedidosAoLlm.add(corpo);
                if (ollamaFora.get()) {
                    return new MockResponse().setResponseCode(503).setBody("{\"error\":\"modelo carregando\"}");
                }
                // 1a rodada: o "LLM" pede a ferramenta; 2a rodada (ja com o resultado): responde em texto
                String mensagem = corpo.contains("\"role\":\"tool\"")
                        ? "{\"role\":\"assistant\",\"content\":\"Voce esta no nivel INTERMEDIARIO.\"}"
                        : "{\"role\":\"assistant\",\"content\":\"\",\"tool_calls\":[{\"function\":"
                          + "{\"name\":\"consultarMinhaCompetencia\",\"arguments\":{}}}]}";
                return new MockResponse().setHeader("Content-Type", "application/json").setBody(
                        "{\"model\":\"qwen2.5:0.5b\",\"created_at\":\"2026-11-30T12:00:00Z\",\"message\":" + mensagem
                        + ",\"done\":true,\"done_reason\":\"stop\",\"prompt_eval_count\":10,\"eval_count\":5}");
            }
        });
        try {
            ollama.start();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    @DynamicPropertySource
    static void propriedades(DynamicPropertyRegistry r) {
        r.add("agente.plataforma.url", PlataformaFalsa::url);
        r.add("agente.llm.modo", () -> "ollama");
        r.add("spring.ai.ollama.base-url", () -> "http://localhost:" + ollama.getPort());
    }

    @Autowired
    MockMvc mvc;

    @BeforeEach
    void limpar() {
        PlataformaFalsa.recebidas.clear();
        pedidosAoLlm.clear();
        ollamaFora.set(false);
    }

    @Test
    @DisplayName("CT-LLM-01 LLM real decide a ferramenta; o Spring AI executa com o JWT do usuario e audita")
    void llmChamaFerramenta() throws Exception {
        perguntar(30, "como estou indo?")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.llm").value("ollama:qwen2.5:0.5b"))
                .andExpect(jsonPath("$.ferramentasUsadas[0]").value("consultarMinhaCompetencia"))
                .andExpect(jsonPath("$.resposta").value("Voce esta no nivel INTERMEDIARIO."));

        RecordedRequest naPlataforma = PlataformaFalsa.proxima();
        assertThat(naPlataforma.getPath()).isEqualTo("/api/colaboradores/30/competencia");
        assertThat(naPlataforma.getHeader("Authorization")).isEqualTo("Bearer t30");

        String primeiroPedido = pedidosAoLlm.poll(1, TimeUnit.SECONDS);
        assertThat(primeiroPedido)
                .as("o LLM so recebe as ferramentas do papel e nunca o token")
                .contains("consultarMinhaCompetencia", "proporConclusaoDeCurso")
                .doesNotContain("proporSolicitacaoDeTreinamento", "consultarCompetenciaDeColaborador", "t30\"");
    }

    @Test
    @DisplayName("CT-LLM-02 Ollama fora: a conversa cai para o modo simulado e continua funcionando")
    void fallbackSimulado() throws Exception {
        ollamaFora.set(true);
        perguntar(31, "mostre o ranking")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.llm").value("simulado (fallback: ollama indisponivel)"))
                .andExpect(jsonPath("$.resposta", containsString("Ranking")));
    }

    private org.springframework.test.web.servlet.ResultActions perguntar(long usuario, String mensagem) throws Exception {
        return mvc.perform(post("/api/agentes/conversas").contentType(MediaType.APPLICATION_JSON)
                .content("{\"mensagem\":\"" + mensagem + "\"}")
                .header("X-Usuario-Id", usuario).header("X-Usuario-Papel", "COLABORADOR")
                .header("Authorization", "Bearer t" + usuario));
    }
}
