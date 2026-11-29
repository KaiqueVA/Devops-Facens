package br.facens.gamificacao.competencia.application;

/** ML fora do ar e nenhuma classificacao anterior para devolver. Vira HTTP 503 + Retry-After. */
public class ClassificacaoIndisponivelException extends RuntimeException {

    public ClassificacaoIndisponivelException(Long colaboradorId, Throwable causa) {
        super("Servico de ML indisponivel e o colaborador " + colaboradorId
                + " ainda nao tem classificacao anterior. Tente novamente em instantes.", causa);
    }
}
