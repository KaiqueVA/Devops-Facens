package br.facens.gamificacao.gateway;

import static org.assertj.core.api.Assertions.assertThat;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import javax.crypto.spec.SecretKeySpec;
import okhttp3.mockwebserver.Dispatcher;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

/**
 * RNF03 de ponta a ponta: cliente HTTP real → gateway → Core e agente-service falsos (MockWebServer).
 * Os servicos falsos registram o que receberam, entao da para provar o que o gateway deixou passar.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ExtendWith(OutputCaptureExtension.class)
class GatewayIntegracaoTest {

    static final MockWebServer core = new MockWebServer();
    static final MockWebServer agente = new MockWebServer();
    static final BlockingQueue<RecordedRequest> recebidasPeloCore = new LinkedBlockingQueue<>();
    static final BlockingQueue<RecordedRequest> recebidasPeloAgente = new LinkedBlockingQueue<>();

    static final String RANKING = """
            [{"posicao":1,"alunoId":1,"email":"ana.souza@teste.com","plano":"PREMIUM","cursosConquistados":12,"moedas":5},
             {"posicao":2,"alunoId":2,"email":"bruno@teste.com","plano":"BASICO","cursosConquistados":3,"moedas":0}]""";

    static {
        core.setDispatcher(new Dispatcher() {
            @Override
            public MockResponse dispatch(RecordedRequest req) {
                recebidasPeloCore.add(req);
                String caminho = req.getPath() == null ? "" : req.getPath().split("\\?")[0];
                if (caminho.equals("/") || caminho.equals("/index.html")) {
                    return new MockResponse().setHeader("Content-Type", "text/html").setBody("<html>front</html>");
                }
                if (caminho.equals("/ranking")) {
                    return json(200, RANKING);
                }
                if (caminho.startsWith("/alunos/")) {
                    String id = caminho.split("/")[2];
                    return json(200, "{\"id\":" + id + ",\"email\":\"aluno" + id + "@teste.com\",\"plano\":\"BASICO\"}");
                }
                if (caminho.equals("/api/treinamentos") && "POST".equals(req.getMethod())) {
                    return json(202, "{\"id\":5,\"status\":\"PENDENTE\"}");
                }
                return json(200, "{\"ok\":true}");
            }
        });
        agente.setDispatcher(new Dispatcher() {
            @Override
            public MockResponse dispatch(RecordedRequest req) {
                recebidasPeloAgente.add(req);
                return json(200, "{\"resposta\":\"ola\"}");
            }
        });
        try {
            core.start();
            agente.start();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    static MockResponse json(int status, String corpo) {
        return new MockResponse().setResponseCode(status).setHeader("Content-Type", "application/json").setBody(corpo);
    }

    @DynamicPropertySource
    static void rotas(DynamicPropertyRegistry r) {
        r.add("rotas.core-url", () -> "http://localhost:" + core.getPort());
        r.add("rotas.agente-url", () -> "http://localhost:" + agente.getPort());
    }

    @AfterAll
    static void desligar() throws Exception {
        core.shutdown();
        agente.shutdown();
    }

    @Autowired
    WebTestClient cliente;

    @Autowired
    JwtEncoder encoder;

    @BeforeEach
    void limpar() {
        recebidasPeloCore.clear();
        recebidasPeloAgente.clear();
    }

    // ---------------------------------------------------------------- login

    @Test
    @DisplayName("CT-GW-01 login valido devolve JWT com papel e usuarioId")
    void loginValido() {
        cliente.post().uri("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("usuario", "colaborador", "senha", "colaborador123"))
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.tipo").isEqualTo("Bearer")
                .jsonPath("$.papel").isEqualTo("COLABORADOR")
                .jsonPath("$.usuarioId").isEqualTo(1)
                .jsonPath("$.token").value(t -> assertThat((String) t).matches("^[\\w-]+\\.[\\w-]+\\.[\\w-]+$"));
    }

    @Test
    @DisplayName("CT-GW-02 senha errada ou usuario inexistente: 401 sem token; corpo vazio: 400")
    void loginInvalido() {
        cliente.post().uri("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("usuario", "gestor", "senha", "errada"))
                .exchange()
                .expectStatus().isUnauthorized()
                .expectBody().jsonPath("$.token").doesNotExist().jsonPath("$.erro").exists();
        cliente.post().uri("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("usuario", "ninguem", "senha", "x"))
                .exchange()
                .expectStatus().isUnauthorized();
        cliente.post().uri("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("usuario", "gestor"))
                .exchange()
                .expectStatus().isBadRequest();
    }

    // ---------------------------------------------------------------- autenticacao

    @Test
    @DisplayName("CT-GW-03 sem token: 401 em JSON e a requisicao nem chega ao Core")
    void semToken() throws Exception {
        cliente.get().uri("/ranking").exchange()
                .expectStatus().isUnauthorized()
                .expectHeader().valueEquals(HttpHeaders.WWW_AUTHENTICATE, "Bearer")
                .expectBody().jsonPath("$.erro").exists();
        cliente.get().uri("/api/agentes/conversas").exchange().expectStatus().isUnauthorized();
        assertThat(recebidasPeloCore.poll(300, TimeUnit.MILLISECONDS)).isNull();
        assertThat(recebidasPeloAgente.poll(100, TimeUnit.MILLISECONDS)).isNull();
    }

    @Test
    @DisplayName("CT-GW-04 token expirado, com assinatura de outra chave ou de outro emissor: 401")
    void tokensInvalidos() {
        Instant agora = Instant.now();
        String expirado = emitir(encoder, "gamificacao-gateway", agora.minusSeconds(7200), agora.minusSeconds(3600));
        JwtEncoder outraChave = new NimbusJwtEncoder(new ImmutableSecret<>(new SecretKeySpec(
                "outra-chave-qualquer-com-mais-de-32-bytes".getBytes(StandardCharsets.UTF_8), "HmacSHA256")));
        String assinaturaErrada = emitir(outraChave, "gamificacao-gateway", agora, agora.plusSeconds(600));
        String outroEmissor = emitir(encoder, "outro-sistema", agora, agora.plusSeconds(600));

        for (String token : new String[] {expirado, assinaturaErrada, outroEmissor, "nao-e-um-jwt"}) {
            cliente.get().uri("/ranking").header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .exchange().expectStatus().isUnauthorized();
        }
    }

    @Test
    @DisplayName("CT-GW-05 front, login e health sao publicos")
    void rotasPublicas() {
        cliente.get().uri("/").exchange().expectStatus().isOk();
        cliente.get().uri("/index.html").exchange().expectStatus().isOk()
                .expectBody(String.class).isEqualTo("<html>front</html>");
        cliente.get().uri("/actuator/health").exchange().expectStatus().isOk()
                .expectBody().jsonPath("$.status").isEqualTo("UP");
    }

    // ---------------------------------------------------------------- identidade repassada

    @Test
    @DisplayName("CT-GW-06 Core recebe o JWT e X-Usuario-Id do token; cabecalho forjado pelo cliente e descartado")
    void identidadeRepassada() throws Exception {
        String token = login("colaborador", "colaborador123");
        cliente.get().uri("/api/colaboradores/1/competencia")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .header("X-Usuario-Id", "2")
                .header("X-Usuario-Papel", "GESTOR")
                .exchange()
                .expectStatus().isOk();

        RecordedRequest noCore = recebidasPeloCore.poll(2, TimeUnit.SECONDS);
        assertThat(noCore).isNotNull();
        assertThat(noCore.getHeader("X-Usuario-Id")).isEqualTo("1");
        assertThat(noCore.getHeader("X-Usuario-Papel")).isEqualTo("COLABORADOR");
        assertThat(noCore.getHeader(HttpHeaders.AUTHORIZATION)).isEqualTo("Bearer " + token);
    }

    // ---------------------------------------------------------------- regras por papel

    @Test
    @DisplayName("CT-GW-07 colaborador so acessa os proprios dados: 403 nos de outro e o Core nao e chamado")
    void colaboradorSoVeOsProprios() throws Exception {
        String token = login("colaborador", "colaborador123");
        for (String uri : new String[] {"/api/colaboradores/2/competencia", "/alunos/2", "/alunos/2/recomendacoes"}) {
            cliente.get().uri(uri).header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .exchange()
                    .expectStatus().isForbidden()
                    .expectBody().jsonPath("$.erro").exists();
        }
        cliente.post().uri("/alunos/2/conclusoes").header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).bodyValue("{}")
                .exchange().expectStatus().isForbidden();
        assertThat(recebidasPeloCore.poll(300, TimeUnit.MILLISECONDS)).isNull();

        cliente.get().uri("/alunos/1").header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .exchange().expectStatus().isOk();
    }

    @Test
    @DisplayName("CT-GW-08 so GESTOR pede treinamento, classifica, matricula e usa rotas administrativas")
    void rotasDoGestor() throws Exception {
        String colaborador = login("colaborador", "colaborador123");
        String gestor = login("gestor", "gestor123");

        cliente.post().uri("/api/treinamentos").header(HttpHeaders.AUTHORIZATION, "Bearer " + colaborador)
                .contentType(MediaType.APPLICATION_JSON).bodyValue("{\"modelo\":\"classificador-competencia\"}")
                .exchange().expectStatus().isForbidden();
        cliente.post().uri("/api/competencias/classificacoes").header(HttpHeaders.AUTHORIZATION, "Bearer " + colaborador)
                .contentType(MediaType.APPLICATION_JSON).bodyValue("{}")
                .exchange().expectStatus().isForbidden();
        cliente.post().uri("/alunos").header(HttpHeaders.AUTHORIZATION, "Bearer " + colaborador)
                .contentType(MediaType.APPLICATION_JSON).bodyValue("{}")
                .exchange().expectStatus().isForbidden();
        cliente.get().uri("/eventos/outbox").header(HttpHeaders.AUTHORIZATION, "Bearer " + colaborador)
                .exchange().expectStatus().isForbidden();
        assertThat(recebidasPeloCore.poll(300, TimeUnit.MILLISECONDS)).isNull();

        cliente.post().uri("/api/treinamentos").header(HttpHeaders.AUTHORIZATION, "Bearer " + gestor)
                .contentType(MediaType.APPLICATION_JSON).bodyValue("{\"modelo\":\"classificador-competencia\"}")
                .exchange()
                .expectStatus().isAccepted()
                .expectBody().jsonPath("$.status").isEqualTo("PENDENTE");
        cliente.get().uri("/api/colaboradores/2/competencia").header(HttpHeaders.AUTHORIZATION, "Bearer " + gestor)
                .exchange().expectStatus().isOk();
    }

    @Test
    @DisplayName("CT-GW-09 /api/agentes/** vai para o agente-service com o JWT do usuario")
    void roteiaParaAgente() throws Exception {
        String token = login("colaborador", "colaborador123");
        cliente.post().uri("/api/agentes/conversas").header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).bodyValue("{\"mensagem\":\"oi\"}")
                .exchange()
                .expectStatus().isOk()
                .expectBody().jsonPath("$.resposta").isEqualTo("ola");

        RecordedRequest noAgente = recebidasPeloAgente.poll(2, TimeUnit.SECONDS);
        assertThat(noAgente).isNotNull();
        assertThat(noAgente.getPath()).isEqualTo("/api/agentes/conversas");
        assertThat(noAgente.getHeader(HttpHeaders.AUTHORIZATION)).isEqualTo("Bearer " + token);
        assertThat(noAgente.getHeader("X-Usuario-Id")).isEqualTo("1");
        assertThat(recebidasPeloCore.poll(100, TimeUnit.MILLISECONDS)).isNull();
    }

    // ---------------------------------------------------------------- dados pessoais

    @Test
    @DisplayName("CT-GW-10 ranking: colaborador ve o proprio e-mail e o dos outros mascarado; gestor ve tudo")
    void mascaramentoNoRanking() {
        String colaborador = login("colaborador", "colaborador123");
        cliente.get().uri("/ranking").header(HttpHeaders.AUTHORIZATION, "Bearer " + colaborador)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$[0].email").isEqualTo("ana.souza@teste.com")
                .jsonPath("$[1].email").isEqualTo("b***@teste.com")
                .jsonPath("$[1].cursosConquistados").isEqualTo(3);

        String gestor = login("gestor", "gestor123");
        cliente.get().uri("/ranking").header(HttpHeaders.AUTHORIZATION, "Bearer " + gestor)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$[1].email").isEqualTo("bruno@teste.com");
    }

    @Test
    @DisplayName("CT-GW-11 senha, token e e-mail nunca aparecem no log")
    void logSemDadosPessoais(CapturedOutput saida) {
        cliente.post().uri("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("usuario", "maria.silva@empresa.com", "senha", "SenhaSecreta#1"))
                .exchange().expectStatus().isUnauthorized();
        String token = login("colaborador", "colaborador123");
        cliente.get().uri("/ranking?email=bruno@teste.com").header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .exchange().expectStatus().isOk();
        cliente.get().uri("/alunos/2").header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .exchange().expectStatus().isForbidden();

        assertThat(saida.getAll())
                .contains("login recusado usuario=m***@empresa.com")
                .contains("GET /ranking -> 200 usuarioId=1 papel=COLABORADOR")
                .contains("acesso negado usuario=colaborador GET /alunos/2")
                .contains("GET /alunos/2 -> 403 usuarioId=1 papel=COLABORADOR")
                .doesNotContain("SenhaSecreta#1", "colaborador123", "maria.silva@empresa.com", "bruno@teste.com", token);
    }

    // ---------------------------------------------------------------- utilitarios

    private String login(String usuario, String senha) {
        Map<?, ?> resposta = cliente.post().uri("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("usuario", usuario, "senha", senha))
                .exchange()
                .expectStatus().isOk()
                .expectBody(Map.class).returnResult().getResponseBody();
        return (String) resposta.get("token");
    }

    private static String emitir(JwtEncoder encoder, String emissor, Instant emitidoEm, Instant expiraEm) {
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(emissor).subject("colaborador")
                .issuedAt(emitidoEm).expiresAt(expiraEm)
                .claim("papel", "GESTOR").claim("usuarioId", 1L)
                .build();
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }
}
