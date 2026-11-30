package br.facens.gamificacao.treinamento.domain;

import java.time.Instant;

/** Estado completo da solicitacao de treino, usado para salvar e reconstituir sem expor setters. */
public record EstadoDoTreinamento(
        Long id,
        String modelo,
        StatusTreinamento status,
        String modeloVersao,
        Double acuracia,
        String mensagem,
        Instant criadoEm,
        Instant atualizadoEm) {
}
