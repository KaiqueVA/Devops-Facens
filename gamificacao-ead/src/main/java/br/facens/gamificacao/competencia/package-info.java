/**
 * Modulo Competencia (AF - RF02/RNF01, ADR-007): classifica o nivel de competencia do
 * colaborador com um modelo de ML que roda no ml-service (Python).
 *
 * <p>Hexagonal como o modulo gamificacao (ADR-002): o dominio nao conhece Spring, a
 * aplicacao so conhece portas, e o ml-service e o banco sao adapters trocaveis.
 * Le o colaborador pela API publica {@code gamificacao.api.ConsultaDeAluno} (o
 * colaborador da AF e o aluno ja cadastrado no RF01 da AC1).</p>
 */
package br.facens.gamificacao.competencia;
