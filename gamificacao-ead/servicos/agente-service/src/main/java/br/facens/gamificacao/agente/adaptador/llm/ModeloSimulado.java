package br.facens.gamificacao.agente.adaptador.llm;

import br.facens.gamificacao.agente.dominio.Papel;
import br.facens.gamificacao.agente.ferramentas.ContextoDaConversa;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.StringJoiner;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.ai.model.tool.ToolCallingManager;
import org.springframework.ai.model.tool.ToolExecutionResult;
import org.springframework.ai.tool.ToolCallback;

/**
 * {@link ChatModel} do Spring AI sem LLM: decide a ferramenta por regras
 * ({@link InterpretadorDeIntencao}) e devolve {@code tool calls} de verdade.
 *
 * <p>O resto e o mesmo caminho de um LLM real: o {@link ToolCallingManager} do Spring AI executa as
 * ferramentas {@code @Tool} (ja filtradas por papel e auditadas) e o resultado volta como
 * {@link ToolResponseMessage}. Assim o {@code docker compose up} funciona sem chave nem download de modelo.
 */
public class ModeloSimulado implements ChatModel {

    private static final int MAX_RODADAS = 3;

    private final ToolCallingManager executor;
    private final InterpretadorDeIntencao interpretador = new InterpretadorDeIntencao();
    private final ObjectMapper json;

    public ModeloSimulado(ToolCallingManager executor, ObjectMapper json) {
        this.executor = executor;
        this.json = json;
    }

    @Override
    public ChatOptions getDefaultOptions() {
        // ToolCallingChatOptions: sem isso o ChatClient descarta as ferramentas e o tool context
        return ToolCallingChatOptions.builder().build();
    }

    @Override
    public ChatResponse call(Prompt prompt) {
        Prompt atual = prompt;
        for (int rodada = 0; rodada < MAX_RODADAS; rodada++) {
            ChatResponse resposta = decidir(atual);
            if (!resposta.hasToolCalls() || !ToolCallingChatOptions.isInternalToolExecutionEnabled(atual.getOptions())) {
                return resposta;
            }
            ToolExecutionResult execucao = executor.executeToolCalls(atual, resposta);
            atual = new Prompt(execucao.conversationHistory(), atual.getOptions());
        }
        return texto("Nao consegui concluir o pedido.");
    }

    private ChatResponse decidir(Prompt prompt) {
        List<Message> mensagens = prompt.getInstructions();
        Message ultima = mensagens.get(mensagens.size() - 1);
        if (ultima instanceof ToolResponseMessage respostas) {
            return texto(respostaFinal(respostas));
        }

        Set<String> disponiveis = ferramentasDisponiveis(prompt.getOptions());
        ContextoDaConversa conversa = prompt.getOptions() instanceof ToolCallingChatOptions o
                ? ContextoDaConversa.deMapa(o.getToolContext()) : null;
        boolean gestor = conversa != null && conversa.sessao().papel() == Papel.GESTOR;
        String pergunta = prompt.getUserMessage() == null ? "" : prompt.getUserMessage().getText();

        if (InterpretadorDeIntencao.normalizar(pergunta).contains("aprov")) {
            return texto("Eu nao aprovo nada sozinho: as propostas so sao executadas quando voce clica em "
                    + "Aprovar no cartao da proposta.");
        }
        return interpretador.interpretar(pergunta, gestor)
                .map(i -> disponiveis.contains(i.ferramenta())
                        ? chamarFerramenta(i)
                        : texto("Seu papel nao permite essa acao (ferramenta " + i.ferramenta()
                                + " fora da sua lista). Posso ajudar com: " + String.join(", ", disponiveis) + "."))
                .orElseGet(() -> texto("Posso ajudar com: " + String.join(", ", disponiveis)
                        + ". Exemplos: \"qual meu nivel de competencia?\", \"mostre o ranking\", "
                        + "\"conclui o curso Java com media 9\"."));
    }

    private ChatResponse chamarFerramenta(InterpretadorDeIntencao.Intencao intencao) {
        try {
            var chamada = new AssistantMessage.ToolCall(UUID.randomUUID().toString(), "function",
                    intencao.ferramenta(), json.writeValueAsString(intencao.argumentos()));
            return new ChatResponse(List.of(new Generation(new AssistantMessage("", Map.of(), List.of(chamada)))));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    private String respostaFinal(ToolResponseMessage respostas) {
        StringJoiner texto = new StringJoiner("\n\n");
        for (ToolResponseMessage.ToolResponse r : respostas.getResponses()) {
            texto.add(desembrulhar(r.responseData()));
        }
        return texto.toString();
    }

    /** O Spring AI serializa o retorno String da ferramenta como JSON ("texto"); aqui volta a ser texto. */
    private String desembrulhar(String dado) {
        try {
            JsonNode no = json.readTree(dado);
            return no.isTextual() ? no.asText() : dado;
        } catch (JsonProcessingException e) {
            return dado;
        }
    }

    private static Set<String> ferramentasDisponiveis(ChatOptions opcoes) {
        if (opcoes instanceof ToolCallingChatOptions o && o.getToolCallbacks() != null) {
            return o.getToolCallbacks().stream()
                    .map(ToolCallback::getToolDefinition)
                    .map(d -> d.name())
                    .collect(Collectors.toCollection(java.util.TreeSet::new));
        }
        return Set.of();
    }

    private static ChatResponse texto(String conteudo) {
        return new ChatResponse(List.of(new Generation(new AssistantMessage(conteudo))));
    }
}
