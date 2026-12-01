package br.facens.gamificacao.agente.aplicacao;

import br.facens.gamificacao.agente.dominio.Papel;
import br.facens.gamificacao.agente.dominio.RegistroDeAuditoria;
import br.facens.gamificacao.agente.dominio.Sessao;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Clock;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * RNF03: toda chamada de ferramenta do agente fica registrada (quem, papel, ferramenta,
 * argumentos, resultado e duracao), em log, em memoria (consulta pela API) e em metrica.
 */
@Service
public class Auditoria {

    static final int CAPACIDADE = 1000;
    private static final Logger log = LoggerFactory.getLogger("auditoria.agente");

    private final Deque<RegistroDeAuditoria> registros = new ArrayDeque<>();
    private final AtomicLong sequencia = new AtomicLong();
    private final MeterRegistry metricas;
    private final Clock relogio;

    public Auditoria(MeterRegistry metricas, Clock relogio) {
        this.metricas = metricas;
        this.relogio = relogio;
    }

    public RegistroDeAuditoria registrar(Sessao sessao, String ferramenta, String argumentos, String resultado,
                                         long duracaoMs) {
        RegistroDeAuditoria r = new RegistroDeAuditoria(sequencia.incrementAndGet(), relogio.instant(),
                sessao.usuarioId(), sessao.papel(), ferramenta, resumir(argumentos), resultado, duracaoMs);
        synchronized (registros) {
            registros.addFirst(r);
            if (registros.size() > CAPACIDADE) {
                registros.removeLast();
            }
        }
        log.info("ferramenta={} resultado={} usuarioId={} papel={} argumentos={} {}ms",
                ferramenta, resultado, r.usuarioId(), r.papel(), r.argumentos(), duracaoMs);
        metricas.counter("agente_ferramentas", "ferramenta", ferramenta, "resultado", resultado).increment();
        return r;
    }

    /** Gestor ve tudo; os demais papeis so o que eles mesmos acionaram. Mais recentes primeiro. */
    public List<RegistroDeAuditoria> visiveisPara(Sessao sessao) {
        synchronized (registros) {
            return registros.stream()
                    .filter(r -> sessao.papel() == Papel.GESTOR || r.usuarioId().equals(sessao.usuarioId()))
                    .toList();
        }
    }

    private static String resumir(String argumentos) {
        if (argumentos == null) {
            return "{}";
        }
        String umaLinha = argumentos.replaceAll("\\s+", " ").trim();
        return umaLinha.length() > 300 ? umaLinha.substring(0, 300) + "..." : umaLinha;
    }
}
