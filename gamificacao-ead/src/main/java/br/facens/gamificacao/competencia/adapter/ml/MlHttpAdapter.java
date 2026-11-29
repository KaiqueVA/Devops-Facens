package br.facens.gamificacao.competencia.adapter.ml;

import br.facens.gamificacao.competencia.application.port.ClassificadorDeCompetencia;
import br.facens.gamificacao.competencia.application.port.MlIndisponivelException;
import br.facens.gamificacao.competencia.domain.Avaliacao;
import br.facens.gamificacao.competencia.domain.NivelDeCompetencia;
import java.time.Duration;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Adapter HTTP/JSON para o ml-service (FastAPI), ADR-007.
 *
 * <ul>
 *   <li><b>Timeout</b> (RNF01): conexao 300 ms + leitura 1,5 s cabem no orcamento de 2 s
 *       do requisito. Qualquer falha, timeout ou 4xx/5xx vira {@link MlIndisponivelException}.</li>
 *   <li><b>Cache</b> (RNF01): o modelo e deterministico, entao a mesma avaliacao (mesmas notas
 *       e cursos) devolve o mesmo nivel. Resultados ficam em memoria por {@code ml.cache.ttl-ms}
 *       (60 s); picos de avaliacoes repetidas nao chegam ao ml-service. Trade-off: uma versao
 *       nova do modelo leva ate 60 s para valer para entradas ja cacheadas.</li>
 * </ul>
 */
@Component
public class MlHttpAdapter implements ClassificadorDeCompetencia {

    private final RestClient cliente;
    private final Cache cache;

    public MlHttpAdapter(@Value("${ml.url:http://localhost:8001}") String url,
                         @Value("${ml.timeout.conexao-ms:300}") long conexaoMs,
                         @Value("${ml.timeout.classificacao-ms:1500}") long leituraMs,
                         @Value("${ml.cache.ttl-ms:60000}") long ttlMs,
                         @Value("${ml.cache.max-entradas:10000}") int maxEntradas) {
        SimpleClientHttpRequestFactory fabrica = new SimpleClientHttpRequestFactory();
        fabrica.setConnectTimeout(Duration.ofMillis(conexaoMs));
        fabrica.setReadTimeout(Duration.ofMillis(leituraMs));
        this.cliente = RestClient.builder().baseUrl(url).requestFactory(fabrica).build();
        this.cache = new Cache(ttlMs, maxEntradas);
    }

    @Override
    public ResultadoDoModelo classificar(Long colaboradorId, List<Avaliacao> avaliacoes, int cursosConcluidos) {
        String chave = chave(avaliacoes, cursosConcluidos);
        ResultadoDoModelo emCache = cache.buscar(chave);
        if (emCache != null) {
            return emCache;
        }
        ResultadoDoModelo novo = chamarMl(colaboradorId, avaliacoes, cursosConcluidos);
        cache.guardar(chave, novo);
        return novo;
    }

    private ResultadoDoModelo chamarMl(Long colaboradorId, List<Avaliacao> avaliacoes, int cursosConcluidos) {
        try {
            List<Map<String, Object>> corpoAvaliacoes = avaliacoes.stream()
                    .map(a -> Map.<String, Object>of("competencia", a.competencia(),
                            "acertos", a.acertos(), "total", a.total()))
                    .toList();
            RespostaMl r = cliente.post().uri("/classificacoes")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("colaboradorId", colaboradorId, "avaliacoes", corpoAvaliacoes,
                            "cursosConcluidos", cursosConcluidos))
                    .retrieve()
                    .body(RespostaMl.class);
            if (r == null || r.nivel() == null || r.modeloVersao() == null) {
                throw new MlIndisponivelException("Resposta vazia do ml-service", null);
            }
            return new ResultadoDoModelo(NivelDeCompetencia.valueOf(r.nivel()), r.confianca(), r.modeloVersao());
        } catch (RestClientException e) {
            Throwable raiz = e.getMostSpecificCause();
            throw new MlIndisponivelException("Falha ao chamar /classificacoes: "
                    + raiz.getClass().getSimpleName() + " - " + raiz.getMessage(), e);
        } catch (IllegalArgumentException e) {
            throw new MlIndisponivelException("ml-service devolveu nivel desconhecido: " + e.getMessage(), e);
        }
    }

    /** As features do modelo nao dependem da ordem das avaliacoes nem do colaborador. */
    static String chave(List<Avaliacao> avaliacoes, int cursosConcluidos) {
        return avaliacoes.stream()
                .sorted(Comparator.comparing(Avaliacao::competencia)
                        .thenComparingInt(Avaliacao::acertos).thenComparingInt(Avaliacao::total))
                .map(a -> a.competencia() + ":" + a.acertos() + "/" + a.total())
                .collect(Collectors.joining(";")) + "|" + cursosConcluidos;
    }

    public long getCacheAcertos() {
        return cache.acertos.get();
    }

    public long getCacheFalhas() {
        return cache.falhas.get();
    }

    record RespostaMl(Long colaboradorId, String nivel, double confianca, String modeloVersao) {
    }

    /** LRU com expiracao, sem dependencia nova (uma lib de cache seria exagero para isto). */
    private static final class Cache {

        private final long ttlNanos;
        private final Map<String, Entrada> mapa;
        private final AtomicLong acertos = new AtomicLong();
        private final AtomicLong falhas = new AtomicLong();

        Cache(long ttlMs, int maxEntradas) {
            this.ttlNanos = Duration.ofMillis(ttlMs).toNanos();
            this.mapa = new LinkedHashMap<>(256, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, Entrada> maisAntiga) {
                    return size() > maxEntradas;
                }
            };
        }

        synchronized ResultadoDoModelo buscar(String chave) {
            Entrada e = mapa.get(chave);
            if (e == null || System.nanoTime() > e.expiraEm) {
                if (e != null) {
                    mapa.remove(chave);
                }
                falhas.incrementAndGet();
                return null;
            }
            acertos.incrementAndGet();
            return e.valor;
        }

        synchronized void guardar(String chave, ResultadoDoModelo valor) {
            if (ttlNanos > 0) {
                mapa.put(chave, new Entrada(valor, System.nanoTime() + ttlNanos));
            }
        }

        private record Entrada(ResultadoDoModelo valor, long expiraEm) {
        }
    }
}
