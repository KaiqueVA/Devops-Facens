package br.facens.gamificacao.agente.dominio;

import java.time.Instant;

/**
 * Uma chamada de ferramenta do agente (ou a execucao de uma proposta aprovada).
 *
 * @param resultado OK, PROPOSTA (acao virou proposta), NEGADA (papel sem permissao) ou ERRO
 */
public record RegistroDeAuditoria(long sequencia, Instant quando, Long usuarioId, Papel papel, String ferramenta,
                                  String argumentos, String resultado, long duracaoMs) {

    public static final String OK = "OK";
    public static final String PROPOSTA = "PROPOSTA";
    public static final String NEGADA = "NEGADA";
    public static final String ERRO = "ERRO";
}
