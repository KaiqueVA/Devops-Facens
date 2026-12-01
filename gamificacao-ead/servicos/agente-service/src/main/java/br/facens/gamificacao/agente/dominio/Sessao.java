package br.facens.gamificacao.agente.dominio;

import java.util.Objects;

/**
 * Quem esta conversando com o agente, como o gateway afirmou (X-Usuario-Id / X-Usuario-Papel)
 * e o JWT do proprio usuario, que o agente usa para chamar a plataforma.
 */
public record Sessao(Long usuarioId, Papel papel, String token) {

    public Sessao {
        Objects.requireNonNull(usuarioId, "usuarioId");
        Objects.requireNonNull(papel, "papel");
        Objects.requireNonNull(token, "token");
    }

    @Override
    public String toString() { // o token nunca vai para log nem para o LLM
        return "Sessao[usuarioId=" + usuarioId + ", papel=" + papel + "]";
    }
}
