package br.facens.gamificacao.agente.dominio;

public class PropostaJaDecididaException extends RuntimeException {
    public PropostaJaDecididaException(long id, StatusProposta status) {
        super("Proposta " + id + " ja foi decidida (" + status + ")");
    }
}
