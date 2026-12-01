package br.facens.gamificacao.agente.adaptador.llm;

import java.text.Normalizer;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * "Cerebro" do modo simulado: regras de palavra-chave que escolhem uma ferramenta e os argumentos.
 * So existe para o agente funcionar no {@code docker compose up} sem LLM nem chave (ADR-010).
 * Sem Spring: testado isoladamente.
 */
public final class InterpretadorDeIntencao {

    private static final Pattern NUMERO = Pattern.compile("(\\d+(?:[.,]\\d+)?)");
    private static final Pattern MEDIA = Pattern.compile("(?:media|nota)\\s*(?:de|foi|=|:)?\\s*(\\d+(?:[.,]\\d+)?)");
    private static final Pattern CURSO = Pattern.compile(
            "curso\\s+(?:de\\s+|do\\s+|da\\s+)?[\"']?(.+?)[\"']?(?:\\s+com\\b|\\s*,|\\s+e\\s+tirei|\\s+media|\\s+nota|$)");
    private static final Pattern COLABORADOR = Pattern.compile("(?:colaborador|aluno)\\s*(?:#|n[oº]?\\s*)?(\\d+)");

    /** Ferramenta escolhida e argumentos (JSON simples). */
    public record Intencao(String ferramenta, Map<String, Object> argumentos) {
    }

    public Optional<Intencao> interpretar(String mensagem, boolean gestor) {
        String original = semAcento(mensagem); // mesma posicao de cada letra, com as maiusculas do usuario
        String t = original.toLowerCase(Locale.ROOT);
        if (t.isBlank()) {
            return Optional.empty();
        }
        if (contem(t, "conclu", "terminei", "finalizei", "acabei o curso")) {
            Map<String, Object> args = new LinkedHashMap<>();
            Matcher curso = CURSO.matcher(t);
            if (curso.find()) {
                args.put("curso", capitalizar(original.substring(curso.start(1), curso.end(1)).strip()));
            }
            Matcher media = MEDIA.matcher(t);
            Matcher numero = NUMERO.matcher(t);
            if (media.find()) {
                args.put("media", Double.valueOf(media.group(1).replace(',', '.')));
            } else if (numero.find()) {
                args.put("media", Double.valueOf(numero.group(1).replace(',', '.')));
            }
            return Optional.of(new Intencao("proporConclusaoDeCurso", args));
        }
        if (contem(t, "treinamento", "treinar", "treino", "retreinar", "novo modelo")) {
            if (contem(t, "status", "andamento", "lista", "como esta", "como estao", "quais", "acompanh", "ver ")) {
                return Optional.of(new Intencao("consultarTreinamentos", Map.of()));
            }
            return Optional.of(new Intencao("proporSolicitacaoDeTreinamento", Map.of()));
        }
        if (contem(t, "ranking", "posicao", "colocacao", "lider", "primeiro lugar", "top")) {
            Matcher numero = NUMERO.matcher(t);
            return Optional.of(new Intencao("consultarRanking",
                    numero.find() ? Map.of("tamanho", (int) Double.parseDouble(numero.group(1).replace(',', '.')))
                            : Map.of()));
        }
        if (contem(t, "competencia", "nivel", "classificacao", "classificado")) {
            Matcher colaborador = COLABORADOR.matcher(t);
            if (gestor && colaborador.find()) {
                return Optional.of(new Intencao("consultarCompetenciaDeColaborador",
                        Map.of("colaboradorId", Long.valueOf(colaborador.group(1)))));
            }
            return Optional.of(new Intencao("consultarMinhaCompetencia", Map.of()));
        }
        if (contem(t, "recomend", "sugest", "sugira", "o que estudar", "proximo curso", "qual curso", "quais cursos")) {
            return Optional.of(new Intencao("recomendarCursos", Map.of()));
        }
        return Optional.empty();
    }

    static String normalizar(String s) {
        return semAcento(s).toLowerCase(Locale.ROOT);
    }

    private static String semAcento(String s) {
        if (s == null) {
            return "";
        }
        return Normalizer.normalize(s, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .replaceAll("\\s+", " ")
                .strip();
    }

    private static boolean contem(String texto, String... termos) {
        for (String termo : termos) {
            if (texto.contains(termo)) {
                return true;
            }
        }
        return false;
    }

    private static String capitalizar(String s) {
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}
