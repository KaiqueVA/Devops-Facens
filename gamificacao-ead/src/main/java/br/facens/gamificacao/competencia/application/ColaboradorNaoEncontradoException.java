package br.facens.gamificacao.competencia.application;

/** Colaborador (aluno do RF01) inexistente. Vira HTTP 404. */
public class ColaboradorNaoEncontradoException extends RuntimeException {

    public ColaboradorNaoEncontradoException(Long id) {
        super("Colaborador " + id + " nao encontrado");
    }
}
