package br.facens.gamificacao.treinamento.adapter.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.facens.gamificacao.treinamento.domain.StatusTreinamento;
import br.facens.gamificacao.treinamento.domain.Treinamento;
import java.time.Instant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

/** Adapter JPA com H2 real: ida e volta do agregado sem expor a entidade de persistencia. */
@DataJpaTest
@Import(TreinamentoRepositorioJpa.class)
class TreinamentoRepositorioJpaTest {

    @Autowired
    private TreinamentoRepositorioJpa repositorio;

    @Test
    @DisplayName("CT-JPA-TRN-01 - salvar gera id e buscarPorId reconstitui o mesmo estado")
    void salvarEBuscar() {
        Treinamento salvo = repositorio.salvar(new Treinamento("classificador-competencia", Instant.now()));

        assertTrue(salvo.getId() != null && salvo.getId() > 0);
        var encontrado = repositorio.buscarPorId(salvo.getId());
        assertTrue(encontrado.isPresent());
        assertEquals(StatusTreinamento.PENDENTE, encontrado.get().getStatus());
        assertEquals("classificador-competencia", encontrado.get().getModelo());
    }

    @Test
    @DisplayName("CT-JPA-TRN-02 - buscarPorId de um id inexistente devolve vazio")
    void buscarPorIdInexistente() {
        assertTrue(repositorio.buscarPorId(999_999L).isEmpty());
    }

    @Test
    @DisplayName("CT-JPA-TRN-03 - atualizar o status persiste a versao e a acuracia")
    void atualizarStatusPersiste() {
        Treinamento salvo = repositorio.salvar(new Treinamento("classificador-competencia", Instant.now()));
        salvo.atualizarStatus(StatusTreinamento.EM_TREINAMENTO, null, null, null, Instant.now());
        salvo.atualizarStatus(StatusTreinamento.CONCLUIDO, "v4", 0.95, null, Instant.now());
        repositorio.salvar(salvo);

        var atualizado = repositorio.buscarPorId(salvo.getId());
        assertEquals(StatusTreinamento.CONCLUIDO, atualizado.get().getStatus());
        assertEquals("v4", atualizado.get().getModeloVersao());
        assertEquals(0.95, atualizado.get().getAcuracia());
    }

    @Test
    @DisplayName("CT-JPA-TRN-04 - listarTodos devolve todas as solicitacoes gravadas")
    void listarTodos() {
        repositorio.salvar(new Treinamento("modelo-a", Instant.now()));
        repositorio.salvar(new Treinamento("modelo-b", Instant.now()));

        assertEquals(2, repositorio.listarTodos().size());
    }
}
