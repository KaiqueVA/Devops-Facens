package br.facens.gamificacao.agente.dominio;

/** Acoes que alteram dados. O agente nunca as executa: so propoe, e o usuario aprova ou recusa. */
public enum TipoDeAcao {
    /** RF05: pedir o treino de um novo modelo de classificacao (so GESTOR). */
    SOLICITAR_TREINAMENTO,
    /** RF01/AC1: registrar a conclusao de um curso do proprio colaborador. */
    CONCLUIR_CURSO
}
