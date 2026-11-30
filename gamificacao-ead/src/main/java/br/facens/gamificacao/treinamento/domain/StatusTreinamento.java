package br.facens.gamificacao.treinamento.domain;

/**
 * Ciclo de vida de uma solicitacao de treino. {@code ordem()} sustenta a idempotencia:
 * so avanca quando o status novo e estritamente posterior ao atual (ver
 * {@link Treinamento#atualizarStatus}). CONCLUIDO e FALHOU sao terminais e empatam em
 * ordem: uma vez num deles, nenhum status seguinte (igual ou nao) e aceito.
 */
public enum StatusTreinamento {

    PENDENTE(0),
    EM_TREINAMENTO(1),
    CONCLUIDO(2),
    FALHOU(2);

    private final int ordem;

    StatusTreinamento(int ordem) {
        this.ordem = ordem;
    }

    public int ordem() {
        return ordem;
    }

    public boolean terminal() {
        return this == CONCLUIDO || this == FALHOU;
    }
}
