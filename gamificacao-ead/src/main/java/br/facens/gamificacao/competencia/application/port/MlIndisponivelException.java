package br.facens.gamificacao.competencia.application.port;

/** O ml-service nao respondeu a tempo, respondeu erro ou esta fora do ar. */
public class MlIndisponivelException extends RuntimeException {

    public MlIndisponivelException(String mensagem, Throwable causa) {
        super(mensagem, causa);
    }
}
