package br.facens.gamificacao.agente.ferramentas;

import br.facens.gamificacao.agente.aplicacao.Auditoria;
import br.facens.gamificacao.agente.aplicacao.PoliticaDeFerramentas;
import br.facens.gamificacao.agente.aplicacao.porta.PlataformaGamificacao;
import br.facens.gamificacao.agente.dominio.RegistroDeAuditoria;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.ai.tool.metadata.ToolMetadata;

/**
 * Envolve cada ferramenta: confere a politica do papel (defesa em profundidade, alem de a
 * ferramenta nem ser oferecida ao LLM) e audita toda chamada, inclusive as negadas e as que falharam.
 */
public class FerramentaAuditada implements ToolCallback {

    private final ToolCallback ferramenta;
    private final PoliticaDeFerramentas politica;
    private final Auditoria auditoria;

    public FerramentaAuditada(ToolCallback ferramenta, PoliticaDeFerramentas politica, Auditoria auditoria) {
        this.ferramenta = ferramenta;
        this.politica = politica;
        this.auditoria = auditoria;
    }

    public String nome() {
        return ferramenta.getToolDefinition().name();
    }

    @Override
    public ToolDefinition getToolDefinition() {
        return ferramenta.getToolDefinition();
    }

    @Override
    public ToolMetadata getToolMetadata() {
        return ferramenta.getToolMetadata();
    }

    @Override
    public String call(String argumentos) {
        throw new IllegalStateException("ferramenta " + nome() + " exige o contexto da conversa");
    }

    @Override
    public String call(String argumentos, ToolContext toolContext) {
        ContextoDaConversa conversa = ContextoDaConversa.de(toolContext);
        conversa.ferramentasChamadas().add(nome());
        if (!politica.permite(conversa.sessao().papel(), nome())) {
            auditoria.registrar(conversa.sessao(), nome(), argumentos, RegistroDeAuditoria.NEGADA, 0);
            return "NEGADA: o papel " + conversa.sessao().papel() + " nao pode usar a ferramenta " + nome() + ".";
        }
        int propostasAntes = conversa.propostasCriadas().size();
        long inicio = System.nanoTime();
        try {
            String resposta = ferramenta.call(argumentos, toolContext);
            String resultado = conversa.propostasCriadas().size() > propostasAntes
                    ? RegistroDeAuditoria.PROPOSTA : RegistroDeAuditoria.OK;
            auditoria.registrar(conversa.sessao(), nome(), argumentos, resultado, ms(inicio));
            return resposta;
        } catch (RuntimeException e) {
            auditoria.registrar(conversa.sessao(), nome(), argumentos, RegistroDeAuditoria.ERRO, ms(inicio));
            return "ERRO ao usar " + nome() + ": " + explicar(e);
        }
    }

    /** Mensagem para o LLM/usuario; nunca a stack trace. */
    static String explicar(Throwable e) {
        for (Throwable t = e; t != null; t = t.getCause()) {
            if (t instanceof PlataformaGamificacao.PlataformaRecusouException r) {
                return switch (r.status()) {
                    case 403 -> "a plataforma negou o acesso para o seu papel";
                    case 404 -> "nao encontrei esse dado na plataforma (" + r.getMessage() + ")";
                    default -> "a plataforma respondeu " + r.status() + " (" + r.getMessage() + ")";
                };
            }
            if (t instanceof PlataformaGamificacao.PlataformaIndisponivelException) {
                return "a plataforma esta indisponivel no momento, tente de novo em instantes";
            }
        }
        return "falha inesperada";
    }

    private static long ms(long inicio) {
        return (System.nanoTime() - inicio) / 1_000_000;
    }
}
