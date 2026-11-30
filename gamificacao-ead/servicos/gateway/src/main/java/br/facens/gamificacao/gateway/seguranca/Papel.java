package br.facens.gamificacao.gateway.seguranca;

/** Papeis da AF. Vao no claim {@code papel} do JWT e viram {@code ROLE_<papel>} no Spring Security. */
public enum Papel {
    COLABORADOR,
    GESTOR;

    public String autoridade() {
        return "ROLE_" + name();
    }
}
