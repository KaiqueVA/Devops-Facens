package br.facens.gamificacao.competencia.domain;

/** Avaliacao que nao faz sentido (ex.: mais acertos que questoes). Vira HTTP 400. */
public class AvaliacaoInvalidaException extends RuntimeException {

    public AvaliacaoInvalidaException(String mensagem) {
        super(mensagem);
    }
}
