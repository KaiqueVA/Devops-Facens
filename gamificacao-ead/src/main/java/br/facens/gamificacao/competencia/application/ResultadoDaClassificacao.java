package br.facens.gamificacao.competencia.application;

import br.facens.gamificacao.competencia.domain.Classificacao;

/**
 * O que o caso de uso devolve. {@code origem} diz de onde veio a resposta:
 * ML = classificacao nova; ULTIMA_CLASSIFICACAO = o ML estava fora e devolvemos a
 * ultima registrada (degradado=true), no mesmo espirito do ADR-003.
 */
public record ResultadoDaClassificacao(Classificacao classificacao, String origem, boolean degradado) {

    public static final String ORIGEM_ML = "ML";
    public static final String ORIGEM_ULTIMA = "ULTIMA_CLASSIFICACAO";
}
