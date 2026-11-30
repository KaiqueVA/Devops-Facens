package br.facens.gamificacao.treinamento.adapter.rabbit;

/** Contrato JSON da fila {@code ml.treinamento.status}, publicado pelo ml-service. */
public record StatusTreinamentoMensagem(Long treinamentoId, String status, String modeloVersao, Double acuracia,
                                        String mensagem) {
}
