package br.facens.gamificacao.agente.adaptador.llm;

import br.facens.gamificacao.agente.aplicacao.AgenteDeOrientacao;
import br.facens.gamificacao.agente.ferramentas.CatalogoDeFerramentas;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.model.tool.ToolCallingManager;
import org.springframework.ai.ollama.OllamaChatModel;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Escolhe o "cerebro" do agente por {@code agente.llm.modo} (variavel {@code AGENTE_LLM}):
 * {@code simulado} (padrao, funciona sem nada externo) ou {@code ollama} (LLM local).
 */
@Configuration
class LlmConfig {

    private static final Logger log = LoggerFactory.getLogger(LlmConfig.class);

    @Bean
    AgenteDeOrientacao agenteDeOrientacao(CatalogoDeFerramentas catalogo, ToolCallingManager executor,
                                          ObjectMapper json, ObjectProvider<OllamaChatModel> ollama,
                                          @Value("${agente.llm.modo:simulado}") String modo,
                                          @Value("${spring.ai.ollama.chat.options.model:-}") String modelo) {
        ModeloSimulado simulado = new ModeloSimulado(executor, json);
        boolean usarOllama = "ollama".equalsIgnoreCase(modo.strip());
        OllamaChatModel modeloOllama = usarOllama ? ollama.getIfAvailable() : null;
        AgenteDeOrientacao agente = new AgenteDeOrientacao(catalogo, simulado, modeloOllama, modelo);
        log.info("agente de orientacao no modo {}{}", agente.modo(),
                agente.modo() == AgenteDeOrientacao.Modo.OLLAMA ? " (modelo " + modelo + ", fallback simulado)" : "");
        return agente;
    }
}
