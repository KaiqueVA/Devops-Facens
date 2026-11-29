package br.facens.gamificacao.competencia.adapter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.facens.gamificacao.competencia.adapter.ml.MlHttpAdapter;
import br.facens.gamificacao.competencia.application.port.ClassificadorDeCompetencia.ResultadoDoModelo;
import br.facens.gamificacao.competencia.application.port.MlIndisponivelException;
import br.facens.gamificacao.competencia.domain.Avaliacao;
import br.facens.gamificacao.competencia.domain.NivelDeCompetencia;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Adapter contra um "ml-service" falso (HttpServer da JDK): resposta normal, 5xx,
 * lentidao acima do timeout, servico desligado e cache. Prova que toda falha chega ao
 * caso de uso como MlIndisponivelException, em tempo limitado (RNF01).
 */
class MlHttpAdapterTest {

    private static final List<Avaliacao> AVALIACOES = List.of(new Avaliacao("java", 7, 10),
            new Avaliacao("sql", 4, 10));
    private static final String RESPOSTA_OK =
            "{\"colaboradorId\":1,\"nivel\":\"INTERMEDIARIO\",\"confianca\":0.82,\"modeloVersao\":\"v1\",\"extra\":1}";

    private HttpServer servidor;
    private final AtomicInteger requisicoes = new AtomicInteger();

    private MlHttpAdapter adapter(String url, long ttlMs) {
        return new MlHttpAdapter(url, 300, 500, ttlMs, 100);
    }

    private String mlFalso(int status, long atrasoMs, String corpo) throws IOException {
        servidor = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        servidor.createContext("/", troca -> {
            requisicoes.incrementAndGet();
            troca.getRequestBody().readAllBytes();
            try {
                Thread.sleep(atrasoMs);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            byte[] bytes = corpo.getBytes(StandardCharsets.UTF_8);
            troca.getResponseHeaders().add("Content-Type", "application/json");
            troca.sendResponseHeaders(status, bytes.length == 0 ? -1 : bytes.length);
            troca.getResponseBody().write(bytes);
            troca.close();
        });
        servidor.start();
        return "http://localhost:" + servidor.getAddress().getPort();
    }

    @AfterEach
    void desligar() {
        if (servidor != null) {
            servidor.stop(0);
        }
    }

    @Test
    @DisplayName("CT-ML-01 - ML no ar: converte o contrato e ignora campos extras")
    void mlNoAr() throws IOException {
        ResultadoDoModelo r = adapter(mlFalso(200, 0, RESPOSTA_OK), 0).classificar(1L, AVALIACOES, 3);

        assertEquals(NivelDeCompetencia.INTERMEDIARIO, r.nivel());
        assertEquals(0.82, r.confianca());
        assertEquals("v1", r.modeloVersao());
    }

    @Test
    @DisplayName("CT-ML-02 - ML devolve 503 ou nivel desconhecido: MlIndisponivelException")
    void mlComErro() throws IOException {
        MlHttpAdapter a = adapter(mlFalso(503, 0, "{\"detail\":\"carregando\"}"), 0);
        assertThrows(MlIndisponivelException.class, () -> a.classificar(1L, AVALIACOES, 3));
        desligar();

        MlHttpAdapter b = adapter(mlFalso(200, 0,
                "{\"nivel\":\"GURU\",\"confianca\":1,\"modeloVersao\":\"v1\"}"), 0);
        assertThrows(MlIndisponivelException.class, () -> b.classificar(1L, AVALIACOES, 3));
    }

    @Test
    @DisplayName("CT-ML-03 - ML lento: corta no timeout de leitura, bem abaixo dos 2 s do RNF01")
    void mlLento() throws IOException {
        MlHttpAdapter a = adapter(mlFalso(200, 3000, RESPOSTA_OK), 0);
        long inicio = System.nanoTime();

        assertThrows(MlIndisponivelException.class, () -> a.classificar(1L, AVALIACOES, 3));

        long ms = (System.nanoTime() - inicio) / 1_000_000;
        assertTrue(ms < 1500, "deveria cortar em ~500 ms, levou " + ms + " ms");
    }

    @Test
    @DisplayName("CT-ML-04 - ML desligado: falha imediata")
    void mlDesligado() throws IOException {
        int porta;
        try (ServerSocket s = new ServerSocket(0)) {
            porta = s.getLocalPort();
        }
        MlHttpAdapter a = adapter("http://localhost:" + porta, 0);
        assertThrows(MlIndisponivelException.class, () -> a.classificar(1L, AVALIACOES, 3));
    }

    @Test
    @DisplayName("CT-ML-05 - cache: mesma avaliacao (em qualquer ordem) nao chama o ML de novo")
    void cache() throws IOException {
        MlHttpAdapter a = adapter(mlFalso(200, 0, RESPOSTA_OK), 60_000);

        a.classificar(1L, AVALIACOES, 3);
        a.classificar(2L, List.of(AVALIACOES.get(1), AVALIACOES.get(0)), 3);  // outra ordem, outro colaborador
        a.classificar(1L, AVALIACOES, 4);                                     // cursos diferentes: nova chamada

        assertEquals(2, requisicoes.get());
        assertEquals(1, a.getCacheAcertos());
        assertEquals(2, a.getCacheFalhas());
    }

    @Test
    @DisplayName("CT-ML-06 - cache expira (ttl) e falha do ML nao e cacheada")
    void cacheExpiraENaoGuardaFalha() throws Exception {
        MlHttpAdapter a = adapter(mlFalso(200, 0, RESPOSTA_OK), 50);
        a.classificar(1L, AVALIACOES, 3);
        Thread.sleep(80);
        a.classificar(1L, AVALIACOES, 3);
        assertEquals(2, requisicoes.get());
        desligar();

        MlHttpAdapter b = adapter(mlFalso(500, 0, "{}"), 60_000);
        assertThrows(MlIndisponivelException.class, () -> b.classificar(1L, AVALIACOES, 3));
        assertThrows(MlIndisponivelException.class, () -> b.classificar(1L, AVALIACOES, 3));
    }
}
