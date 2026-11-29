package br.facens.gamificacao.competencia.domain;

import java.util.List;

/** Resultado de uma avaliacao de competencia feita pelo colaborador (ex.: java, 7 de 10). */
public record Avaliacao(String competencia, int acertos, int total) {

    public static final int MAXIMO_POR_PEDIDO = 20;

    public Avaliacao {
        if (competencia == null || competencia.isBlank() || competencia.trim().length() > 50) {
            throw new AvaliacaoInvalidaException("competencia deve ter de 1 a 50 caracteres");
        }
        competencia = competencia.trim().toLowerCase();
        if (total < 1 || total > 1000) {
            throw new AvaliacaoInvalidaException("total de questoes de " + competencia + " deve ser de 1 a 1000");
        }
        if (acertos < 0 || acertos > total) {
            throw new AvaliacaoInvalidaException("acertos de " + competencia + " deve ficar entre 0 e " + total);
        }
    }

    /** Regra do pedido: pelo menos 1 e no maximo 20 avaliacoes. */
    public static List<Avaliacao> validarLote(List<Avaliacao> avaliacoes) {
        if (avaliacoes == null || avaliacoes.isEmpty()) {
            throw new AvaliacaoInvalidaException("informe ao menos uma avaliacao");
        }
        if (avaliacoes.size() > MAXIMO_POR_PEDIDO) {
            throw new AvaliacaoInvalidaException("no maximo " + MAXIMO_POR_PEDIDO + " avaliacoes por pedido");
        }
        return List.copyOf(avaliacoes);
    }
}
