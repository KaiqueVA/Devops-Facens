package br.facens.gamificacao.agente.dominio;

public class PropostaNaoEncontradaException extends RuntimeException {
    public PropostaNaoEncontradaException(long id) {
        super("Proposta " + id + " nao encontrada");
    }
}
