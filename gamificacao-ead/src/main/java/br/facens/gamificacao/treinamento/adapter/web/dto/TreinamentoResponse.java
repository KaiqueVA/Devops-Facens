package br.facens.gamificacao.treinamento.adapter.web.dto;

import br.facens.gamificacao.treinamento.domain.Treinamento;
import java.time.Instant;

public record TreinamentoResponse(Long id, String modelo, String status, String modeloVersao, Double acuracia,
                                  String mensagem, Instant criadoEm, Instant atualizadoEm) {

    public static TreinamentoResponse de(Treinamento t) {
        return new TreinamentoResponse(t.getId(), t.getModelo(), t.getStatus().name(), t.getModeloVersao(),
                t.getAcuracia(), t.getMensagem(), t.getCriadoEm(), t.getAtualizadoEm());
    }
}
