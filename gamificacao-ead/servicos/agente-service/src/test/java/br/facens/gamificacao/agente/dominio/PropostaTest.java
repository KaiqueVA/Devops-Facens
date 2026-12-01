package br.facens.gamificacao.agente.dominio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Regras da proposta sem Spring (RF04: so age com autorizacao do usuario). */
class PropostaTest {

    final Sessao dono = new Sessao(1L, Papel.COLABORADOR, "t1");
    final Instant agora = Instant.parse("2026-11-30T12:00:00Z");

    Proposta nova() {
        return new Proposta(1, dono, TipoDeAcao.CONCLUIR_CURSO, Map.of("curso", "Java", "media", 9.0),
                "Registrar conclusao", agora);
    }

    @Test
    @DisplayName("CT-PRP-01 nasce PENDENTE_APROVACAO; aprovada vira APROVADA e depois EXECUTADA ou FALHOU")
    void ciclo() {
        Proposta p = nova();
        assertThat(p.status()).isEqualTo(StatusProposta.PENDENTE_APROVACAO);
        p.aprovar(dono, agora);
        assertThat(p.status()).isEqualTo(StatusProposta.APROVADA);
        p.registrarExecucao(false, "plataforma fora");
        assertThat(p.status()).isEqualTo(StatusProposta.FALHOU);
        assertThat(p.resultado()).isEqualTo("plataforma fora");
    }

    @Test
    @DisplayName("CT-PRP-02 so o dono (mesmo id e papel) decide; para os outros a proposta 'nao existe'")
    void soODono() {
        Proposta p = nova();
        assertThatThrownBy(() -> p.aprovar(new Sessao(2L, Papel.COLABORADOR, "t2"), agora))
                .isInstanceOf(PropostaNaoEncontradaException.class);
        assertThatThrownBy(() -> p.recusar(new Sessao(1L, Papel.GESTOR, "t1"), agora))
                .isInstanceOf(PropostaNaoEncontradaException.class);
        assertThat(p.status()).isEqualTo(StatusProposta.PENDENTE_APROVACAO);
    }

    @Test
    @DisplayName("CT-PRP-03 uma decisao so: nao aprova duas vezes nem aprova depois de recusar")
    void umaDecisao() {
        Proposta aprovada = nova();
        aprovada.aprovar(dono, agora);
        assertThatThrownBy(() -> aprovada.aprovar(dono, agora)).isInstanceOf(PropostaJaDecididaException.class);

        Proposta recusada = nova();
        recusada.recusar(dono, agora);
        assertThatThrownBy(() -> recusada.aprovar(dono, agora)).isInstanceOf(PropostaJaDecididaException.class);
        assertThatThrownBy(() -> recusada.registrarExecucao(true, "x")).isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("CT-PRP-04 o token da sessao nunca aparece no toString (logs)")
    void tokenForaDoLog() {
        assertThat(dono.toString()).doesNotContain("t1").contains("usuarioId=1");
    }
}
