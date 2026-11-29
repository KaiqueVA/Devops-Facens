package br.facens.gamificacao.competencia.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.facens.gamificacao.competencia.application.port.ClassificacaoRepositorio;
import br.facens.gamificacao.competencia.application.port.ClassificadorDeCompetencia;
import br.facens.gamificacao.competencia.application.port.MlIndisponivelException;
import br.facens.gamificacao.competencia.domain.Avaliacao;
import br.facens.gamificacao.competencia.domain.AvaliacaoInvalidaException;
import br.facens.gamificacao.competencia.domain.Classificacao;
import br.facens.gamificacao.competencia.domain.NivelDeCompetencia;
import br.facens.gamificacao.gamificacao.api.ConsultaDeAluno;
import br.facens.gamificacao.gamificacao.api.ResumoDoAluno;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Caso de uso testado so com fakes das portas: sem Spring, sem banco, sem mocks (ADR-002). */
class ClassificacaoServiceTest {

    private static final Instant AGORA = Instant.parse("2026-12-01T12:00:00Z");
    private static final List<Avaliacao> AVALIACOES = List.of(new Avaliacao("java", 7, 10));

    private final ConsultaDeAluno colaboradores = id -> id == 1L
            ? Optional.of(new ResumoDoAluno(1L, "BASICO", 4, 4, 0)) : Optional.empty();
    private final RepositorioEmMemoria repositorio = new RepositorioEmMemoria();
    private final ClassificadorFalso ml = new ClassificadorFalso();
    private final ClassificacaoService service = new ClassificacaoService(colaboradores, ml, repositorio,
            Clock.fixed(AGORA, ZoneOffset.UTC));

    @Test
    @DisplayName("CT-CMP-05 - ML no ar: classifica, registra e usa os cursos que o Core conhece")
    void mlNoAr() {
        ResultadoDaClassificacao r = service.classificar(1L, AVALIACOES, null);

        assertEquals(ResultadoDaClassificacao.ORIGEM_ML, r.origem());
        assertFalse(r.degradado());
        assertEquals(NivelDeCompetencia.INTERMEDIARIO, r.classificacao().nivel());
        assertEquals(AGORA, r.classificacao().classificadaEm());
        assertEquals(4, ml.ultimosCursos, "sem cursosConcluidos no pedido, usa o historico do colaborador");
        assertEquals(1, repositorio.salvas.size());
        assertEquals(1, service.getClassificacoesPeloMl());
    }

    @Test
    @DisplayName("CT-CMP-06 - cursosConcluidos informado no pedido tem precedencia")
    void cursosDoPedido() {
        service.classificar(1L, AVALIACOES, 9);
        assertEquals(9, ml.ultimosCursos);
    }

    @Test
    @DisplayName("CT-CMP-07 - ML fora e com historico: devolve a ultima classificacao, degradada")
    void mlForaComHistorico() {
        service.classificar(1L, AVALIACOES, null);
        ml.fora = true;

        ResultadoDaClassificacao r = service.classificar(1L, AVALIACOES, null);

        assertTrue(r.degradado());
        assertEquals(ResultadoDaClassificacao.ORIGEM_ULTIMA, r.origem());
        assertEquals("v1", r.classificacao().modeloVersao());
        assertEquals(1, repositorio.salvas.size(), "resposta degradada nao vira registro novo");
        assertEquals(1, service.getClassificacoesDegradadas());
    }

    @Test
    @DisplayName("CT-CMP-08 - ML fora e sem historico: ClassificacaoIndisponivelException (503)")
    void mlForaSemHistorico() {
        ml.fora = true;
        assertThrows(ClassificacaoIndisponivelException.class, () -> service.classificar(1L, AVALIACOES, null));
        assertEquals(1, service.getClassificacoesIndisponiveis());
    }

    @Test
    @DisplayName("CT-CMP-09 - colaborador inexistente e pedido invalido nao chegam ao ML")
    void validacoes() {
        assertThrows(ColaboradorNaoEncontradoException.class, () -> service.classificar(99L, AVALIACOES, null));
        assertThrows(AvaliacaoInvalidaException.class, () -> service.classificar(1L, List.of(), null));
        assertThrows(ColaboradorNaoEncontradoException.class, () -> service.ultimaDo(99L));
        assertEquals(0, ml.chamadas);
    }

    @Test
    @DisplayName("CT-CMP-10 - consulta devolve a ultima classificacao registrada")
    void consulta() {
        assertTrue(service.ultimaDo(1L).isEmpty());
        service.classificar(1L, AVALIACOES, null);
        ml.proxima = NivelDeCompetencia.AVANCADO;
        service.classificar(1L, AVALIACOES, null);
        assertEquals(NivelDeCompetencia.AVANCADO, service.ultimaDo(1L).orElseThrow().nivel());
    }

    static final class ClassificadorFalso implements ClassificadorDeCompetencia {
        boolean fora;
        int chamadas;
        int ultimosCursos = -1;
        NivelDeCompetencia proxima = NivelDeCompetencia.INTERMEDIARIO;

        @Override
        public ResultadoDoModelo classificar(Long colaboradorId, List<Avaliacao> avaliacoes, int cursosConcluidos) {
            chamadas++;
            ultimosCursos = cursosConcluidos;
            if (fora) {
                throw new MlIndisponivelException("Connection refused", null);
            }
            return new ResultadoDoModelo(proxima, 0.8, "v1");
        }
    }

    static final class RepositorioEmMemoria implements ClassificacaoRepositorio {
        final List<Classificacao> salvas = new ArrayList<>();

        @Override
        public Classificacao salvar(Classificacao c) {
            salvas.add(c);
            return c;
        }

        @Override
        public Optional<Classificacao> ultimaDo(Long colaboradorId) {
            for (int i = salvas.size() - 1; i >= 0; i--) {
                if (salvas.get(i).colaboradorId().equals(colaboradorId)) {
                    return Optional.of(salvas.get(i));
                }
            }
            return Optional.empty();
        }
    }
}
