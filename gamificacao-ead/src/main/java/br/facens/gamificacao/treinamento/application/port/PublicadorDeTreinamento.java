package br.facens.gamificacao.treinamento.application.port;

import java.time.Instant;

/**
 * Porta de saida que publica a solicitacao de treino para o consumidor assincrono
 * (ml-service). RNF02: publicar aqui nao pode falhar por causa do ml-service estar fora —
 * a fila e o banco e que precisam estar no ar, nao o consumidor.
 */
public interface PublicadorDeTreinamento {

    void publicarSolicitacao(Long treinamentoId, String modelo, Instant solicitadoEm);
}
