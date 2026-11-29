package br.facens.gamificacao.competencia.application;

import br.facens.gamificacao.competencia.application.port.ClassificacaoRepositorio;
import br.facens.gamificacao.competencia.application.port.ClassificadorDeCompetencia;
import br.facens.gamificacao.competencia.application.port.MlIndisponivelException;
import br.facens.gamificacao.competencia.domain.Avaliacao;
import br.facens.gamificacao.competencia.domain.Classificacao;
import br.facens.gamificacao.gamificacao.api.ConsultaDeAluno;
import br.facens.gamificacao.gamificacao.api.ResumoDoAluno;
import java.time.Clock;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * RF02 - classificar o nivel de competencia (ADR-007).
 *
 * <p>Fluxo: confere o colaborador (RF01, via API publica do modulo gamificacao),
 * completa o pedido com o historico de cursos que o Core ja conhece, chama o modelo
 * pela porta e registra o resultado. Se o ML cair, responde rapido com a ultima
 * classificacao (degradada) ou 503: nunca segura a requisicao alem do timeout (RNF01).</p>
 */
@Service
public class ClassificacaoService {

    private static final Logger LOG = LoggerFactory.getLogger(ClassificacaoService.class);

    private final ConsultaDeAluno colaboradores;
    private final ClassificadorDeCompetencia classificador;
    private final ClassificacaoRepositorio repositorio;
    private final Clock relogio;

    /** Contadores lidos pelas metricas (Prometheus). */
    private final AtomicLong classificacoesPeloMl = new AtomicLong();
    private final AtomicLong classificacoesDegradadas = new AtomicLong();
    private final AtomicLong classificacoesIndisponiveis = new AtomicLong();

    @Autowired
    public ClassificacaoService(ConsultaDeAluno colaboradores, ClassificadorDeCompetencia classificador,
                                ClassificacaoRepositorio repositorio) {
        this(colaboradores, classificador, repositorio, Clock.systemUTC());
    }

    public ClassificacaoService(ConsultaDeAluno colaboradores, ClassificadorDeCompetencia classificador,
                                ClassificacaoRepositorio repositorio, Clock relogio) {
        this.colaboradores = colaboradores;
        this.classificador = classificador;
        this.repositorio = repositorio;
        this.relogio = relogio;
    }

    /**
     * @param cursosConcluidos opcional; se nulo, usa o que o Core ja sabe do colaborador
     */
    public ResultadoDaClassificacao classificar(Long colaboradorId, List<Avaliacao> avaliacoes,
                                                Integer cursosConcluidos) {
        List<Avaliacao> lote = Avaliacao.validarLote(avaliacoes);
        ResumoDoAluno colaborador = colaboradores.buscarResumo(colaboradorId)
                .orElseThrow(() -> new ColaboradorNaoEncontradoException(colaboradorId));
        int cursos = cursosConcluidos != null ? Math.max(0, cursosConcluidos) : colaborador.cursosConcluidos();

        try {
            ClassificadorDeCompetencia.ResultadoDoModelo r = classificador.classificar(colaboradorId, lote, cursos);
            Classificacao nova = repositorio.salvar(new Classificacao(colaboradorId, r.nivel(), r.confianca(),
                    r.modeloVersao(), relogio.instant()));
            classificacoesPeloMl.incrementAndGet();
            return new ResultadoDaClassificacao(nova, ResultadoDaClassificacao.ORIGEM_ML, false);
        } catch (MlIndisponivelException e) {
            Optional<Classificacao> anterior = repositorio.ultimaDo(colaboradorId);
            if (anterior.isPresent()) {
                classificacoesDegradadas.incrementAndGet();
                LOG.warn("ML indisponivel, devolvendo a ultima classificacao do colaborador {}: {}",
                        colaboradorId, e.getMessage());
                return new ResultadoDaClassificacao(anterior.get(), ResultadoDaClassificacao.ORIGEM_ULTIMA, true);
            }
            classificacoesIndisponiveis.incrementAndGet();
            LOG.warn("ML indisponivel e colaborador {} sem historico: {}", colaboradorId, e.getMessage());
            throw new ClassificacaoIndisponivelException(colaboradorId, e);
        }
    }

    public Optional<Classificacao> ultimaDo(Long colaboradorId) {
        if (colaboradores.buscarResumo(colaboradorId).isEmpty()) {
            throw new ColaboradorNaoEncontradoException(colaboradorId);
        }
        return repositorio.ultimaDo(colaboradorId);
    }

    public long getClassificacoesPeloMl() {
        return classificacoesPeloMl.get();
    }

    public long getClassificacoesDegradadas() {
        return classificacoesDegradadas.get();
    }

    public long getClassificacoesIndisponiveis() {
        return classificacoesIndisponiveis.get();
    }
}
