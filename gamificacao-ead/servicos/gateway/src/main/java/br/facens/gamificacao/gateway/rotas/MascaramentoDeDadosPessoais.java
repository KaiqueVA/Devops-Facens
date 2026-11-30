package br.facens.gamificacao.gateway.rotas;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.List;
import java.util.Set;

/**
 * RNF03, protecao de dados: mascara e-mail e CPF de registros que nao sao do usuario do token.
 *
 * <p>O dono de um objeto JSON e o primeiro campo encontrado entre {@code alunoId},
 * {@code colaboradorId} e {@code id}. Objeto sem dono identificavel e mascarado (padrao seguro).
 * Nao depende de Spring: a regra e testada sem subir o gateway.
 */
public final class MascaramentoDeDadosPessoais {

    static final Set<String> CAMPOS_PESSOAIS = Set.of("email", "cpf");
    static final List<String> CAMPOS_DE_DONO = List.of("alunoId", "colaboradorId", "id");

    private final ObjectMapper json;

    public MascaramentoDeDadosPessoais(ObjectMapper json) {
        this.json = json;
    }

    /** Devolve o corpo com os dados pessoais de terceiros mascarados. Corpo que nao e JSON volta igual. */
    public String mascarar(String corpo, Long usuarioId) {
        if (corpo == null || corpo.isBlank() || !pareceJson(corpo)) {
            return corpo;
        }
        try {
            JsonNode raiz = json.readTree(corpo);
            return percorrer(raiz, usuarioId) ? json.writeValueAsString(raiz) : corpo;
        } catch (JsonProcessingException e) {
            return corpo;
        }
    }

    /** @return true se alterou algo */
    private boolean percorrer(JsonNode no, Long usuarioId) {
        boolean alterou = false;
        if (no.isObject()) {
            ObjectNode objeto = (ObjectNode) no;
            if (!ehDoUsuario(objeto, usuarioId)) {
                for (String campo : CAMPOS_PESSOAIS) {
                    JsonNode valor = objeto.get(campo);
                    if (valor != null && valor.isTextual()) {
                        objeto.put(campo, "cpf".equals(campo) ? mascararCpf(valor.asText()) : mascararEmail(valor.asText()));
                        alterou = true;
                    }
                }
            }
            for (JsonNode filho : objeto) {
                alterou |= percorrer(filho, usuarioId);
            }
        } else if (no.isArray()) {
            for (JsonNode filho : no) {
                alterou |= percorrer(filho, usuarioId);
            }
        }
        return alterou;
    }

    private static boolean ehDoUsuario(ObjectNode objeto, Long usuarioId) {
        if (usuarioId == null) {
            return false;
        }
        for (String campo : CAMPOS_DE_DONO) {
            JsonNode dono = objeto.get(campo);
            if (dono != null && !dono.isNull()) {
                return dono.asText().equals(String.valueOf(usuarioId));
            }
        }
        return false;
    }

    private static boolean pareceJson(String corpo) {
        char c = corpo.stripLeading().charAt(0);
        return c == '{' || c == '[';
    }

    /** {@code maria.silva@teste.com} → {@code m***@teste.com}. */
    public static String mascararEmail(String email) {
        if (email == null || email.isEmpty()) {
            return email;
        }
        int arroba = email.indexOf('@');
        if (arroba <= 0) {
            return email.charAt(0) + "***";
        }
        return email.charAt(0) + "***" + email.substring(arroba);
    }

    /** {@code 123.456.789-09} → {@code ***.***.***-09}. */
    public static String mascararCpf(String cpf) {
        String digitos = cpf == null ? "" : cpf.replaceAll("\\D", "");
        return digitos.length() < 2 ? "***" : "***.***.***-" + digitos.substring(digitos.length() - 2);
    }

    /** Para logs: e-mail mascarado; outro texto fica com o primeiro caractere. */
    public static String mascararIdentificador(String valor) {
        if (valor == null || valor.isEmpty()) {
            return "-";
        }
        return valor.contains("@") ? mascararEmail(valor) : valor.charAt(0) + "***";
    }
}
