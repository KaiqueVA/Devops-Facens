/**
 * Modulo Treinamento (AF - RF05/RNF02, ADR-008): acompanha as solicitacoes de treino de
 * modelos de ML e continua aceitando pedidos mesmo com o ml-service fora do ar.
 *
 * <p>Hexagonal como os modulos gamificacao (ADR-002) e competencia (ADR-007): o dominio nao
 * conhece Spring nem RabbitMQ, a aplicacao so conhece portas, e a fila (publicador da
 * solicitacao, consumidor do status) e o banco sao adapters. A solicitacao e salva como
 * PENDENTE e publicada na fila {@code ml.treinamento.solicitado} antes de responder
 * 202 Accepted: o Core nao espera o ml-service treinar (esse e o papel da mensageria aqui,
 * ao contrario da classificacao do ADR-007, que e sincrona).</p>
 */
package br.facens.gamificacao.treinamento;
