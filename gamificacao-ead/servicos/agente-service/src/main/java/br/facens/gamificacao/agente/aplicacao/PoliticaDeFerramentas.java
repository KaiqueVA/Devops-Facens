package br.facens.gamificacao.agente.aplicacao;

import br.facens.gamificacao.agente.dominio.Papel;
import java.util.EnumMap;
import java.util.Map;
import java.util.Set;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * RNF03: lista de ferramentas permitidas por papel ({@code agente.ferramentas.<PAPEL>} no application.yml).
 * Ferramenta fora da lista nem e oferecida ao LLM e, se for chamada mesmo assim, e negada e auditada.
 */
@ConfigurationProperties("agente")
public class PoliticaDeFerramentas {

    private final Map<Papel, Set<String>> ferramentas = new EnumMap<>(Papel.class);

    public Map<Papel, Set<String>> getFerramentas() {
        return ferramentas;
    }

    public boolean permite(Papel papel, String ferramenta) {
        return permitidas(papel).contains(ferramenta);
    }

    public Set<String> permitidas(Papel papel) {
        return ferramentas.getOrDefault(papel, Set.of());
    }
}
