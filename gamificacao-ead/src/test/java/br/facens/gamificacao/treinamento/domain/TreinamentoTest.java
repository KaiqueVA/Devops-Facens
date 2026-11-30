package br.facens.gamificacao.treinamento.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class TreinamentoTest {

    private static final Instant T0 = Instant.parse("2026-01-01T10:00:00Z");
    private static final Instant T1 = Instant.parse("2026-01-01T10:00:05Z");
    private static final Instant T2 = Instant.parse("2026-01-01T10:00:10Z");

    @Test
    @DisplayName("CT-TRN-01 - solicitar um treino comeca PENDENTE, sem versao nem acuracia")
    void solicitarComecaPendente() {
        Treinamento t = new Treinamento("classificador-competencia", T0);

        assertEquals(StatusTreinamento.PENDENTE, t.getStatus());
        assertEquals("classificador-competencia", t.getModelo());
        assertEquals(T0, t.getCriadoEm());
        assertEquals(T0, t.getAtualizadoEm());
        assertNull(t.getModeloVersao());
        assertNull(t.getAcuracia());
    }

    @Test
    @DisplayName("CT-TRN-02 - modelo em branco e invalido")
    void modeloEmBrancoEInvalido() {
        assertThrows(TreinamentoInvalidoException.class, () -> new Treinamento("  ", T0));
        assertThrows(TreinamentoInvalidoException.class, () -> new Treinamento(null, T0));
    }

    @Test
    @DisplayName("CT-TRN-03 - caminho feliz: PENDENTE -> EM_TREINAMENTO -> CONCLUIDO")
    void caminhoFelizAvancaAteConcluido() {
        Treinamento t = new Treinamento("classificador-competencia", T0);

        assertTrue(t.atualizarStatus(StatusTreinamento.EM_TREINAMENTO, null, null, null, T1));
        assertEquals(StatusTreinamento.EM_TREINAMENTO, t.getStatus());
        assertEquals(T1, t.getAtualizadoEm());

        assertTrue(t.atualizarStatus(StatusTreinamento.CONCLUIDO, "v3", 0.93, null, T2));
        assertEquals(StatusTreinamento.CONCLUIDO, t.getStatus());
        assertEquals("v3", t.getModeloVersao());
        assertEquals(0.93, t.getAcuracia());
        assertEquals(T2, t.getAtualizadoEm());
    }

    @Test
    @DisplayName("CT-TRN-04 - falha registra a mensagem")
    void falhaRegistraMensagem() {
        Treinamento t = new Treinamento("classificador-competencia", T0);
        t.atualizarStatus(StatusTreinamento.EM_TREINAMENTO, null, null, null, T1);

        assertTrue(t.atualizarStatus(StatusTreinamento.FALHOU, null, null, "dataset vazio", T2));
        assertEquals(StatusTreinamento.FALHOU, t.getStatus());
        assertEquals("dataset vazio", t.getMensagem());
    }

    @Test
    @DisplayName("CT-TRN-05 - idempotencia: status repetido e ignorado")
    void statusRepetidoEIgnorado() {
        Treinamento t = new Treinamento("classificador-competencia", T0);
        t.atualizarStatus(StatusTreinamento.EM_TREINAMENTO, null, null, null, T1);
        t.atualizarStatus(StatusTreinamento.CONCLUIDO, "v1", 0.9, null, T2);

        boolean aplicouDeNovo = t.atualizarStatus(StatusTreinamento.CONCLUIDO, "v9", 0.1, null,
                T2.plusSeconds(1));

        assertFalse(aplicouDeNovo);
        assertEquals("v1", t.getModeloVersao());
        assertEquals(0.9, t.getAcuracia());
        assertEquals(T2, t.getAtualizadoEm());
    }

    @Test
    @DisplayName("CT-TRN-06 - idempotencia: status fora de ordem (atrasado) e ignorado")
    void statusForaDeOrdemEIgnorado() {
        Treinamento t = new Treinamento("classificador-competencia", T0);
        t.atualizarStatus(StatusTreinamento.EM_TREINAMENTO, null, null, null, T1);
        t.atualizarStatus(StatusTreinamento.CONCLUIDO, "v1", 0.9, null, T2);

        boolean aplicouAtrasado = t.atualizarStatus(StatusTreinamento.EM_TREINAMENTO, null, null, null,
                T2.plusSeconds(1));

        assertFalse(aplicouAtrasado);
        assertEquals(StatusTreinamento.CONCLUIDO, t.getStatus());
    }

    @Test
    @DisplayName("CT-TRN-07 - CONCLUIDO e FALHOU sao terminais e se excluem mutuamente")
    void concluidoEFalhouSeExcluemMutuamente() {
        Treinamento t = new Treinamento("classificador-competencia", T0);
        t.atualizarStatus(StatusTreinamento.EM_TREINAMENTO, null, null, null, T1);
        t.atualizarStatus(StatusTreinamento.CONCLUIDO, "v1", 0.9, null, T2);

        assertFalse(t.atualizarStatus(StatusTreinamento.FALHOU, null, null, "tarde demais", T2.plusSeconds(1)));
        assertEquals(StatusTreinamento.CONCLUIDO, t.getStatus());
    }

    @Test
    @DisplayName("CT-TRN-08 - reconstituir reproduz o mesmo estado salvo")
    void reconstituirReproduzEstado() {
        Treinamento t = new Treinamento("classificador-competencia", T0);
        t.atualizarStatus(StatusTreinamento.EM_TREINAMENTO, null, null, null, T1);
        EstadoDoTreinamento estadoComId = new EstadoDoTreinamento(5L, t.getModelo(), t.getStatus(),
                t.getModeloVersao(), t.getAcuracia(), t.getMensagem(), t.getCriadoEm(), t.getAtualizadoEm());

        Treinamento reconstituido = Treinamento.reconstituir(estadoComId);

        assertEquals(5L, reconstituido.getId());
        assertEquals(t.getModelo(), reconstituido.getModelo());
        assertEquals(t.getStatus(), reconstituido.getStatus());
        assertEquals(estadoComId, reconstituido.estado());
    }
}
