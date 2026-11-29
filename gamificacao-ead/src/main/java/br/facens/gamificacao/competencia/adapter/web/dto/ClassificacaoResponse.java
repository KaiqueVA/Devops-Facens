package br.facens.gamificacao.competencia.adapter.web.dto;

import br.facens.gamificacao.competencia.application.ResultadoDaClassificacao;
import br.facens.gamificacao.competencia.domain.Classificacao;
import java.time.Instant;

public record ClassificacaoResponse(Long colaboradorId, String nivel, double confianca, String modeloVersao,
                                    Instant classificadaEm, String origem, boolean degradado) {

    public static ClassificacaoResponse de(ResultadoDaClassificacao r) {
        Classificacao c = r.classificacao();
        return new ClassificacaoResponse(c.colaboradorId(), c.nivel().name(), c.confianca(), c.modeloVersao(),
                c.classificadaEm(), r.origem(), r.degradado());
    }

    public static ClassificacaoResponse registrada(Classificacao c) {
        return new ClassificacaoResponse(c.colaboradorId(), c.nivel().name(), c.confianca(), c.modeloVersao(),
                c.classificadaEm(), "REGISTRADA", false);
    }
}
