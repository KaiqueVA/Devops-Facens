package br.facens.gamificacao.agente.ferramentas;

import br.facens.gamificacao.agente.aplicacao.Auditoria;
import br.facens.gamificacao.agente.aplicacao.PoliticaDeFerramentas;
import br.facens.gamificacao.agente.dominio.Papel;
import java.util.Arrays;
import java.util.List;
import org.springframework.ai.support.ToolCallbacks;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.stereotype.Component;

/** Todas as ferramentas {@code @Tool}, ja auditadas, e o recorte que cada papel pode ver. */
@Component
public class CatalogoDeFerramentas {

    private final List<FerramentaAuditada> todas;
    private final PoliticaDeFerramentas politica;

    public CatalogoDeFerramentas(FerramentasDoAgente ferramentas, PoliticaDeFerramentas politica, Auditoria auditoria) {
        this.politica = politica;
        this.todas = Arrays.stream(ToolCallbacks.from(ferramentas))
                .map(f -> new FerramentaAuditada(f, politica, auditoria))
                .toList();
    }

    /** O que o LLM enxerga para este papel: ferramenta fora da lista nem aparece no prompt. */
    public List<ToolCallback> paraPapel(Papel papel) {
        return todas.stream()
                .filter(f -> politica.permite(papel, f.nome()))
                .map(ToolCallback.class::cast)
                .toList();
    }

    public List<FerramentaAuditada> todas() {
        return todas;
    }
}
