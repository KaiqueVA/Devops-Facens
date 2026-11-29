package br.facens.gamificacao.competencia.adapter.web.dto;

import java.util.List;

/**
 * Corpo de POST /api/competencias/classificacoes.
 * {@code cursosConcluidos} e opcional: se ausente, o Core usa o historico do colaborador.
 */
public record ClassificarRequest(Long colaboradorId, List<AvaliacaoDto> avaliacoes, Integer cursosConcluidos) {

    public record AvaliacaoDto(String competencia, Integer acertos, Integer total) {
    }
}
