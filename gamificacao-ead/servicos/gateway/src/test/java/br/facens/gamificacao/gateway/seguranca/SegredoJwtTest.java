package br.facens.gamificacao.gateway.seguranca;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class SegredoJwtTest {

    @Test
    @DisplayName("CT-GW-12 gateway nao sobe com JWT_SEGREDO ausente ou menor que 32 bytes")
    void segredoCurtoImpedeSubida() {
        JwtConfig config = new JwtConfig();
        for (String segredo : new String[] {null, "", "curto-demais"}) {
            SegurancaProperties props = new SegurancaProperties(
                    new SegurancaProperties.Jwt(segredo, "gamificacao-gateway", Duration.ofHours(1)), List.of());
            assertThatThrownBy(() -> config.chaveJwt(props))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("32 bytes");
        }
    }
}
