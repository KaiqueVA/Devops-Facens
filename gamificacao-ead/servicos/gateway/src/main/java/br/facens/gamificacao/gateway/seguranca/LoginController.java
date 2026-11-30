package br.facens.gamificacao.gateway.seguranca;

import br.facens.gamificacao.gateway.rotas.MascaramentoDeDadosPessoais;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * {@code POST /api/auth/login}: unica rota de API publica. Fica no gateway (e nao no Core)
 * para que quem emite e quem valida o token compartilhem o segredo num lugar so.
 */
@RestController
class LoginController {

    private static final Logger log = LoggerFactory.getLogger(LoginController.class);

    private final Autenticacao autenticacao;

    LoginController(Autenticacao autenticacao) {
        this.autenticacao = autenticacao;
    }

    @PostMapping("/api/auth/login")
    ResponseEntity<Map<String, Object>> login(@RequestBody(required = false) LoginRequest req) {
        if (req == null || vazio(req.usuario()) || vazio(req.senha())) {
            return ResponseEntity.badRequest().body(Map.of("erro", "usuario e senha sao obrigatorios"));
        }
        return autenticacao.autenticar(req.usuario(), req.senha())
                .map(t -> {
                    log.info("login ok usuario={} papel={}", t.usuario(), t.papel());
                    return ResponseEntity.ok(Map.<String, Object>of(
                            "token", t.token(),
                            "tipo", "Bearer",
                            "expiraEm", t.expiraEm().toString(),
                            "usuario", t.usuario(),
                            "papel", t.papel().name(),
                            "usuarioId", t.usuarioId()));
                })
                .orElseGet(() -> {
                    // o usuario digitado pode ser um e-mail: so vai para o log mascarado (e a senha nunca)
                    log.warn("login recusado usuario={}", MascaramentoDeDadosPessoais.mascararIdentificador(req.usuario()));
                    return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                            .body(Map.of("erro", "usuario ou senha invalidos"));
                });
    }

    private static boolean vazio(String s) {
        return s == null || s.isBlank();
    }

    record LoginRequest(String usuario, String senha) {
        @Override
        public String toString() { // nunca expor a senha em log/debug
            return "LoginRequest[usuario=" + MascaramentoDeDadosPessoais.mascararIdentificador(usuario) + "]";
        }
    }
}
