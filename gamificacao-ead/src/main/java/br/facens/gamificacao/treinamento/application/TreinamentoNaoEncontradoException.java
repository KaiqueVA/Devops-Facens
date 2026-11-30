package br.facens.gamificacao.treinamento.application;

/** Nao existe solicitacao de treino com o id informado. Vira HTTP 404. */
public class TreinamentoNaoEncontradoException extends RuntimeException {

    public TreinamentoNaoEncontradoException(Long id) {
        super("Treinamento " + id + " nao encontrado");
    }
}
