package br.facens.gamificacao.agente.aplicacao;

import br.facens.gamificacao.agente.adaptador.llm.ModeloSimulado;
import br.facens.gamificacao.agente.dominio.Proposta;
import br.facens.gamificacao.agente.dominio.Sessao;
import br.facens.gamificacao.agente.ferramentas.CatalogoDeFerramentas;
import br.facens.gamificacao.agente.ferramentas.ContextoDaConversa;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.tool.ToolCallback;

/**
 * Agente de orientacao (RF04) com Spring AI: {@link ChatClient} + ferramentas {@code @Tool} filtradas por papel.
 *
 * <p>Modo {@code ollama}: LLM local de verdade; se ele estiver fora ou estourar o timeout antes de usar
 * qualquer ferramenta, a conversa cai para o modo simulado (mesmas ferramentas, mesma auditoria).
 * Modo {@code simulado}: so o {@link ModeloSimulado}.
 */
public class AgenteDeOrientacao {

    private static final Logger log = LoggerFactory.getLogger(AgenteDeOrientacao.class);

    static final String INSTRUCOES = """
            Voce e o assistente de orientacao de uma plataforma de educacao corporativa gamificada.
            Responda sempre em portugues, em poucas frases.
            Use somente as ferramentas disponiveis para obter dados; nunca invente numeros, nomes ou status.
            Acoes que alteram dados (registrar conclusao de curso, pedir treino de modelo) voce NAO executa:
            chame a ferramenta propor... correspondente e diga que a acao so acontece se o usuario aprovar
            no cartao da proposta. Nunca diga que executou uma acao.
            Se o pedido nao couber nas ferramentas disponiveis, diga que o papel do usuario nao permite.
            O usuario atual tem o papel %s.""";

    public enum Modo { SIMULADO, OLLAMA }

    /** Resposta de uma conversa: texto, qual "cerebro" respondeu, ferramentas usadas e propostas criadas. */
    public record Resposta(String texto, String llm, List<String> ferramentasUsadas, List<Proposta> propostas) {
    }

    private final CatalogoDeFerramentas catalogo;
    private final ChatClient simulado;
    private final ChatClient ollama; // null quando o modo e simulado
    private final String nomeDoModelo;

    public AgenteDeOrientacao(CatalogoDeFerramentas catalogo, ModeloSimulado modeloSimulado, ChatModel modeloOllama,
                              String nomeDoModelo) {
        this.catalogo = catalogo;
        this.simulado = ChatClient.create(modeloSimulado);
        this.ollama = modeloOllama == null ? null : ChatClient.create(modeloOllama);
        this.nomeDoModelo = nomeDoModelo;
    }

    public Modo modo() {
        return ollama == null ? Modo.SIMULADO : Modo.OLLAMA;
    }

    public Resposta conversar(Sessao sessao, String mensagem) {
        ContextoDaConversa conversa = ContextoDaConversa.de(sessao);
        List<ToolCallback> ferramentas = catalogo.paraPapel(sessao.papel());
        if (ollama != null) {
            try {
                String texto = perguntar(ollama, conversa, ferramentas, mensagem);
                return resposta(texto, "ollama:" + nomeDoModelo, conversa);
            } catch (RuntimeException e) {
                log.warn("LLM indisponivel ({}): {}", e.getClass().getSimpleName(), e.getMessage());
                if (!conversa.ferramentasChamadas().isEmpty()) {
                    // ja houve efeito (consulta ou proposta): repetir no simulado poderia duplicar proposta
                    return resposta("O modelo de linguagem falhou no meio da conversa. Confira suas propostas "
                            + "e tente de novo.", "ollama:" + nomeDoModelo + " (falhou)", conversa);
                }
                String texto = perguntar(simulado, conversa, ferramentas, mensagem);
                return resposta(texto, "simulado (fallback: ollama indisponivel)", conversa);
            }
        }
        return resposta(perguntar(simulado, conversa, ferramentas, mensagem), "simulado", conversa);
    }

    private static String perguntar(ChatClient cliente, ContextoDaConversa conversa, List<ToolCallback> ferramentas,
                                    String mensagem) {
        return cliente.prompt()
                .system(INSTRUCOES.formatted(conversa.sessao().papel()))
                .user(mensagem)
                .toolCallbacks(ferramentas)
                .toolContext(conversa.comoToolContext())
                .call()
                .content();
    }

    private static Resposta resposta(String texto, String llm, ContextoDaConversa conversa) {
        String conteudo = texto == null || texto.isBlank() ? "Nao obtive resposta do modelo." : texto.strip();
        return new Resposta(conteudo, llm, List.copyOf(conversa.ferramentasChamadas()),
                List.copyOf(conversa.propostasCriadas()));
    }
}
