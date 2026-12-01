package br.facens.gamificacao.agente.aplicacao.porta;

import br.facens.gamificacao.agente.dominio.Sessao;

/**
 * Porta de saida: a plataforma (Core, atras do gateway). Toda chamada leva o JWT do proprio
 * usuario da sessao, entao o agente nunca ve nem altera mais do que o usuario poderia (RNF03).
 */
public interface PlataformaGamificacao {

    /** @return corpo JSON da resposta 2xx */
    String get(String caminho, Sessao sessao);

    /** @return corpo JSON da resposta 2xx */
    String post(String caminho, Object corpo, Sessao sessao);

    /** A plataforma respondeu, mas recusou (4xx/5xx). */
    class PlataformaRecusouException extends RuntimeException {
        private final int status;

        public PlataformaRecusouException(int status, String mensagem) {
            super(mensagem);
            this.status = status;
        }

        public int status() {
            return status;
        }
    }

    /** A plataforma nao respondeu a tempo ou esta fora. */
    class PlataformaIndisponivelException extends RuntimeException {
        public PlataformaIndisponivelException(String mensagem, Throwable causa) {
            super(mensagem, causa);
        }
    }
}
