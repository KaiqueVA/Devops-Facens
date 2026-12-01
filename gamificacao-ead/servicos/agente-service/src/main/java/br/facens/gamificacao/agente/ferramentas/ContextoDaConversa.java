package br.facens.gamificacao.agente.ferramentas;

import br.facens.gamificacao.agente.dominio.Proposta;
import br.facens.gamificacao.agente.dominio.Sessao;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import org.springframework.ai.chat.model.ToolContext;

/**
 * O que acompanha uma conversa ate as ferramentas pelo {@link ToolContext} do Spring AI:
 * a sessao (quem pergunta + JWT) e o que aconteceu durante a conversa. Nada disso vai para o LLM.
 */
public record ContextoDaConversa(Sessao sessao, List<String> ferramentasChamadas, List<Proposta> propostasCriadas) {

    static final String CHAVE = "contextoDaConversa";

    public static ContextoDaConversa de(Sessao sessao) {
        return new ContextoDaConversa(sessao, new CopyOnWriteArrayList<>(), new CopyOnWriteArrayList<>());
    }

    public Map<String, Object> comoToolContext() {
        return Map.of(CHAVE, this);
    }

    public static ContextoDaConversa de(ToolContext toolContext) {
        Object valor = toolContext == null ? null : toolContext.getContext().get(CHAVE);
        if (valor instanceof ContextoDaConversa c) {
            return c;
        }
        throw new IllegalStateException("ferramenta chamada fora de uma conversa (sem sessao)");
    }

    public static ContextoDaConversa deMapa(Map<String, Object> toolContext) {
        return toolContext == null ? null
                : toolContext.get(CHAVE) instanceof ContextoDaConversa c ? c : null;
    }
}
