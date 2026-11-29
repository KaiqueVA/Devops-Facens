package br.facens.gamificacao.competencia.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Instant;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class AvaliacaoTest {

    @Test
    @DisplayName("CT-CMP-01 - avaliacao valida normaliza o nome da competencia")
    void valida() {
        Avaliacao a = new Avaliacao("  Java ", 7, 10);
        assertEquals("java", a.competencia());
    }

    @Test
    @DisplayName("CT-CMP-02 - acertos fora de 0..total, total invalido ou competencia vazia sao rejeitados")
    void invalidas() {
        assertThrows(AvaliacaoInvalidaException.class, () -> new Avaliacao("java", 11, 10));
        assertThrows(AvaliacaoInvalidaException.class, () -> new Avaliacao("java", -1, 10));
        assertThrows(AvaliacaoInvalidaException.class, () -> new Avaliacao("java", 0, 0));
        assertThrows(AvaliacaoInvalidaException.class, () -> new Avaliacao(" ", 1, 10));
        assertThrows(AvaliacaoInvalidaException.class, () -> new Avaliacao("x".repeat(51), 1, 10));
    }

    @Test
    @DisplayName("CT-CMP-03 - pedido precisa de 1 a 20 avaliacoes")
    void lote() {
        assertThrows(AvaliacaoInvalidaException.class, () -> Avaliacao.validarLote(List.of()));
        assertThrows(AvaliacaoInvalidaException.class, () -> Avaliacao.validarLote(null));
        assertThrows(AvaliacaoInvalidaException.class,
                () -> Avaliacao.validarLote(Collections.nCopies(21, new Avaliacao("java", 1, 2))));
        assertEquals(20, Avaliacao.validarLote(Collections.nCopies(20, new Avaliacao("java", 1, 2))).size());
    }

    @Test
    @DisplayName("CT-CMP-04 - classificacao exige dados completos e confianca entre 0 e 1")
    void classificacao() {
        Instant agora = Instant.now();
        assertThrows(IllegalArgumentException.class,
                () -> new Classificacao(1L, NivelDeCompetencia.AVANCADO, 1.2, "v1", agora));
        assertThrows(IllegalArgumentException.class,
                () -> new Classificacao(1L, null, 0.5, "v1", agora));
        assertEquals(NivelDeCompetencia.INICIANTE,
                new Classificacao(1L, NivelDeCompetencia.INICIANTE, 0.9, "v1", agora).nivel());
    }
}
