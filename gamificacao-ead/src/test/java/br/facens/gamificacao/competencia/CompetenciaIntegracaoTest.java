package br.facens.gamificacao.competencia;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.AfterAll;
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
 * RF02 ponta a ponta no Core (HTTP -> caso de uso -> adapter HTTP -> banco), com um
 * ml-service falso que pode ser "desligado" no meio do teste.
 */
@SpringBootTest(properties = "ml.cache.ttl-ms=0")
@AutoConfigureMockMvc
class CompetenciaIntegracaoTest {

    private static final AtomicBoolean ML_NO_AR = new AtomicBoolean(true);
    private static HttpServer ml;

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper json;

    @DynamicPropertySource
    static void mlFalso(DynamicPropertyRegistry registro) throws IOException {
        ml = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        ml.createContext("/classificacoes", troca -> {
            troca.getRequestBody().readAllBytes();
            byte[] corpo = ("{\"colaboradorId\":0,\"nivel\":\"AVANCADO\",\"confianca\":0.91,"
                    + "\"modeloVersao\":\"v3\"}").getBytes(StandardCharsets.UTF_8);
            int status = ML_NO_AR.get() ? 200 : 503;
            troca.getResponseHeaders().add("Content-Type", "application/json");
            troca.sendResponseHeaders(status, corpo.length);
            troca.getResponseBody().write(corpo);
            troca.close();
        });
        ml.start();
        registro.add("ml.url", () -> "http://localhost:" + ml.getAddress().getPort());
    }

    @AfterAll
    static void desligar() {
        ml.stop(0);
    }

    @BeforeEach
    void religar() {
        ML_NO_AR.set(true);
    }

    private long novoColaborador(String email) throws Exception {
        String corpo = mvc.perform(post("/alunos").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        JsonNode no = json.readTree(corpo);
        return no.get("id").asLong();
    }

    private String pedido(long id) {
        return "{\"colaboradorId\":" + id + ",\"avaliacoes\":[{\"competencia\":\"java\",\"acertos\":9,\"total\":10}]}";
    }

    @Test
    @DisplayName("CT-CMP-11 - classifica (201), registra e a consulta devolve a ultima")
    void fluxoFeliz() throws Exception {
        long id = novoColaborador("cmp-feliz@teste.com");

        mvc.perform(get("/api/colaboradores/" + id + "/competencia")).andExpect(status().isNotFound());

        mvc.perform(post("/api/competencias/classificacoes").contentType(MediaType.APPLICATION_JSON)
                        .content(pedido(id)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.colaboradorId").value(id))
                .andExpect(jsonPath("$.nivel").value("AVANCADO"))
                .andExpect(jsonPath("$.modeloVersao").value("v3"))
                .andExpect(jsonPath("$.origem").value("ML"))
                .andExpect(jsonPath("$.degradado").value(false));

        mvc.perform(get("/api/colaboradores/" + id + "/competencia"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nivel").value("AVANCADO"))
                .andExpect(jsonPath("$.confianca").value(0.91));
    }

    @Test
    @DisplayName("CT-CMP-12 - ML fora: 200 degradado com historico, 503 + Retry-After sem historico")
    void mlFora() throws Exception {
        long comHistorico = novoColaborador("cmp-hist@teste.com");
        long semHistorico = novoColaborador("cmp-sem@teste.com");
        mvc.perform(post("/api/competencias/classificacoes").contentType(MediaType.APPLICATION_JSON)
                .content(pedido(comHistorico))).andExpect(status().isCreated());

        ML_NO_AR.set(false);

        mvc.perform(post("/api/competencias/classificacoes").contentType(MediaType.APPLICATION_JSON)
                        .content(pedido(comHistorico)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.degradado").value(true))
                .andExpect(jsonPath("$.origem").value("ULTIMA_CLASSIFICACAO"));

        mvc.perform(post("/api/competencias/classificacoes").contentType(MediaType.APPLICATION_JSON)
                        .content(pedido(semHistorico)))
                .andExpect(status().isServiceUnavailable())
                .andExpect(header().string("Retry-After", "30"));
    }

    @Test
    @DisplayName("CT-CMP-13 - erros de entrada viram 400 e colaborador inexistente vira 404")
    void erros() throws Exception {
        long id = novoColaborador("cmp-erros@teste.com");
        mvc.perform(post("/api/competencias/classificacoes").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"colaboradorId\":" + id
                                + ",\"avaliacoes\":[{\"competencia\":\"java\",\"acertos\":11,\"total\":10}]}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/competencias/classificacoes").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"colaboradorId\":" + id + ",\"avaliacoes\":[]}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/competencias/classificacoes").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"avaliacoes\":[{\"competencia\":\"java\",\"acertos\":1,\"total\":10}]}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/competencias/classificacoes").contentType(MediaType.APPLICATION_JSON)
                        .content(pedido(999_999)))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/colaboradores/999999/competencia")).andExpect(status().isNotFound());
    }
}
