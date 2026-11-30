package br.facens.gamificacao.gateway.seguranca;

import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Configuracao de seguranca do gateway ({@code seguranca.*} no application.yml). */
@ConfigurationProperties("seguranca")
public record SegurancaProperties(Jwt jwt, List<Usuario> usuarios) {

    public SegurancaProperties {
        usuarios = usuarios == null ? List.of() : List.copyOf(usuarios);
    }

    /**
     * @param segredo  chave HS256 (variavel de ambiente {@code JWT_SEGREDO}), minimo de 32 bytes
     * @param emissor  claim {@code iss}; token de outro emissor e recusado
     * @param validade tempo de vida do token
     */
    public record Jwt(String segredo, String emissor, Duration validade) {
    }

    /**
     * Usuario de exemplo da AF.
     *
     * @param senha     no formato do {@code DelegatingPasswordEncoder}: {@code {noop}texto} ou {@code {bcrypt}hash}
     * @param usuarioId id repassado aos servicos em {@code X-Usuario-Id} (colaborador = aluno do RF01)
     */
    public record Usuario(String usuario, String senha, Papel papel, Long usuarioId) {
    }
}
