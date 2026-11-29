package br.facens.gamificacao.competencia.application.port;

import br.facens.gamificacao.competencia.domain.Avaliacao;
import br.facens.gamificacao.competencia.domain.NivelDeCompetencia;
import java.util.List;

/** Porta para o modelo de ML (RF02). Lanca MlIndisponivelException em falha ou timeout. */
public interface ClassificadorDeCompetencia {

    ResultadoDoModelo classificar(Long colaboradorId, List<Avaliacao> avaliacoes, int cursosConcluidos);

    record ResultadoDoModelo(NivelDeCompetencia nivel, double confianca, String modeloVersao) {
    }
}
