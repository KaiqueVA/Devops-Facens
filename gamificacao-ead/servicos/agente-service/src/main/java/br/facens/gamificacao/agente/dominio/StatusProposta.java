package br.facens.gamificacao.agente.dominio;

public enum StatusProposta {
    PENDENTE_APROVACAO,
    RECUSADA,
    /** aprovada pelo usuario, executando na plataforma */
    APROVADA,
    /** aprovada e executada com sucesso na plataforma */
    EXECUTADA,
    /** aprovada, mas a plataforma recusou ou estava fora */
    FALHOU
}
