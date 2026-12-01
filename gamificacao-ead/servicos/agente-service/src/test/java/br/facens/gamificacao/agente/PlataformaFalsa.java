package br.facens.gamificacao.agente;

import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import okhttp3.mockwebserver.Dispatcher;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;

/** Gateway/Core falso: responde os contratos que as ferramentas usam e registra o que recebeu. */
final class PlataformaFalsa {

    static final MockWebServer servidor = new MockWebServer();
    static final BlockingQueue<RecordedRequest> recebidas = new LinkedBlockingQueue<>();

    static {
        servidor.setDispatcher(new Dispatcher() {
            @Override
            public MockResponse dispatch(RecordedRequest req) {
                recebidas.add(req);
                String caminho = req.getPath() == null ? "" : req.getPath();
                String metodo = req.getMethod();
                if (caminho.startsWith("/ranking")) {
                    return json(200, """
                            [{"posicao":1,"alunoId":7,"email":"a***@teste.com","plano":"PREMIUM","cursosConquistados":12,"moedas":5},
                             {"posicao":2,"alunoId":11,"email":"bia@teste.com","plano":"BASICO","cursosConquistados":3,"moedas":0}]""");
                }
                if (caminho.matches("/api/colaboradores/99/competencia")) {
                    return json(403, "{\"erro\":\"seu papel nao permite esta operacao\"}");
                }
                if (caminho.matches("/api/colaboradores/\\d+/competencia")) {
                    String id = caminho.split("/")[3];
                    return json(200, "{\"colaboradorId\":" + id + ",\"nivel\":\"INTERMEDIARIO\",\"confianca\":0.82,"
                            + "\"modeloVersao\":\"v2\",\"degradado\":false}");
                }
                if (caminho.equals("/api/treinamentos") && "POST".equals(metodo)) {
                    return json(202, "{\"id\":5,\"modelo\":\"classificador-competencia\",\"status\":\"PENDENTE\"}");
                }
                if (caminho.equals("/api/treinamentos")) {
                    return json(200, "[{\"id\":5,\"modelo\":\"classificador-competencia\",\"status\":\"CONCLUIDO\","
                            + "\"modeloVersao\":\"v2\",\"acuracia\":0.93}]");
                }
                if (caminho.matches("/alunos/98/conclusoes")) {
                    return json(400, "{\"erro\":\"media invalida\"}");
                }
                if (caminho.matches("/alunos/\\d+/conclusoes") && "POST".equals(metodo)) {
                    return json(200, "{\"id\":" + caminho.split("/")[2] + ",\"cursosConcluidos\":3}");
                }
                if (caminho.matches("/alunos/\\d+/recomendacoes")) {
                    return json(200, "{\"alunoId\":11,\"origem\":\"IA\",\"degradado\":false,\"cursos\":["
                            + "{\"curso\":\"spring\",\"titulo\":\"Spring Boot\",\"score\":0.9,\"motivo\":\"continua Java\"}]}");
                }
                return json(404, "{\"erro\":\"rota desconhecida no teste\"}");
            }
        });
        try {
            servidor.start();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    static String url() {
        return "http://localhost:" + servidor.getPort();
    }

    static MockResponse json(int status, String corpo) {
        return new MockResponse().setResponseCode(status).setHeader("Content-Type", "application/json").setBody(corpo);
    }

    static RecordedRequest proxima() throws InterruptedException {
        return recebidas.poll(2, TimeUnit.SECONDS);
    }

    static RecordedRequest nenhumaEm(long ms) throws InterruptedException {
        return recebidas.poll(ms, TimeUnit.MILLISECONDS);
    }

    private PlataformaFalsa() {
    }
}
