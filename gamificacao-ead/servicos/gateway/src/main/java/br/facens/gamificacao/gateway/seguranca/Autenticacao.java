package br.facens.gamificacao.gateway.seguranca;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

/** Confere usuario e senha e emite o JWT HS256 com os claims {@code papel} e {@code usuarioId}. */
@Service
public class Autenticacao {

    public static final String CLAIM_PAPEL = "papel";
    public static final String CLAIM_USUARIO_ID = "usuarioId";

    // hash de uma senha qualquer: usuario inexistente gasta o mesmo tempo que senha errada
    private static final String SENHA_FICTICIA = "{noop}usuario-inexistente";

    private final SegurancaProperties props;
    private final PasswordEncoder senhas;
    private final JwtEncoder encoder;
    private final Clock relogio;

    public Autenticacao(SegurancaProperties props, PasswordEncoder senhas, JwtEncoder encoder,
                        Optional<Clock> relogio) {
        this.props = props;
        this.senhas = senhas;
        this.encoder = encoder;
        this.relogio = relogio.orElse(Clock.systemUTC());
    }

    public Optional<TokenEmitido> autenticar(String usuario, String senha) {
        if (usuario == null || senha == null) {
            return Optional.empty();
        }
        Optional<SegurancaProperties.Usuario> cadastrado = props.usuarios().stream()
                .filter(u -> u.usuario().equals(usuario))
                .findFirst();
        String hash = cadastrado.map(SegurancaProperties.Usuario::senha).orElse(SENHA_FICTICIA);
        boolean confere = senhas.matches(senha, hash);
        return cadastrado.filter(u -> confere).map(this::emitir);
    }

    TokenEmitido emitir(SegurancaProperties.Usuario u) {
        Instant agora = relogio.instant();
        Instant expiraEm = agora.plus(props.jwt().validade());
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(props.jwt().emissor())
                .subject(u.usuario())
                .issuedAt(agora)
                .expiresAt(expiraEm)
                .claim(CLAIM_PAPEL, u.papel().name())
                .claim(CLAIM_USUARIO_ID, u.usuarioId())
                .build();
        String token = encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
        return new TokenEmitido(token, expiraEm, u.usuario(), u.papel(), u.usuarioId());
    }

    public record TokenEmitido(String token, Instant expiraEm, String usuario, Papel papel, Long usuarioId) {
    }
}
