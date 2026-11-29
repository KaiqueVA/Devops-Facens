package br.facens.gamificacao.competencia.domain;

import java.time.Instant;

/** Uma classificacao registrada: qual modelo disse o que, com que confianca e quando. */
public record Classificacao(Long colaboradorId, NivelDeCompetencia nivel, double confianca,
                            String modeloVersao, Instant classificadaEm) {

    public Classificacao {
        if (colaboradorId == null || nivel == null || modeloVersao == null || classificadaEm == null) {
            throw new IllegalArgumentException("classificacao incompleta");
        }
        if (confianca < 0 || confianca > 1) {
            throw new IllegalArgumentException("confianca deve ficar entre 0 e 1");
        }
    }
}
