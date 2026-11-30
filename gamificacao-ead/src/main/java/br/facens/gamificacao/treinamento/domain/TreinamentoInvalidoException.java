package br.facens.gamificacao.treinamento.domain;

/** Pedido de treino que nao faz sentido (ex.: nome do modelo em branco). Vira HTTP 400. */
public class TreinamentoInvalidoException extends RuntimeException {

    public TreinamentoInvalidoException(String mensagem) {
        super(mensagem);
    }
}
