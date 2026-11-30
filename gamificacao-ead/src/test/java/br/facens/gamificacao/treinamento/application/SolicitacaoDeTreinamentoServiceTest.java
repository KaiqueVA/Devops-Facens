package br.facens.gamificacao.treinamento.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.facens.gamificacao.treinamento.application.port.PublicadorDeTreinamento;
import br.facens.gamificacao.treinamento.application.port.TreinamentoRepositorio;
import br.facens.gamificacao.treinamento.domain.StatusTreinamento;
import br.facens.gamificacao.treinamento.domain.Treinamento;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** CT-SRV-TRN: caso de uso testado so com fakes das portas, sem Spring, sem Mockito. */
class SolicitacaoDeTreinamentoServiceTest {

    private RepositorioEmMemoria repositorio;
    private PublicadorFalso publicador;
    private Clock relogio;
    private SolicitacaoDeTreinamentoService service;

    @BeforeEach
    void montarService() {
        repositorio = new RepositorioEmMemoria();
        publicador = new PublicadorFalso();
        relogio = Clock.fixed(Instant.parse("2026-01-01T10:00:00Z"), ZoneOffset.UTC);
        service = new SolicitacaoDeTreinamentoService(repositorio, publicador, relogio);
    }

    @Test
    @DisplayName("RF05 - solicitar grava PENDENTE e publica na fila antes de responder")
    void solicitarGravaPendenteEPublica() {
        Treinamento salvo = service.solicitar("classificador-competencia");

        assertEquals(StatusTreinamento.PENDENTE, salvo.getStatus());
        assertEquals(1, publicador.publicacoes.size());
        assertEquals(salvo.getId(), publicador.publicacoes.get(0).treinamentoId());
        assertEquals("classificador-competencia", publicador.publicacoes.get(0).modelo());
    }

    @Test
    @DisplayName("solicitar nunca fala com o ml-service: so persiste e publica na fila (base do RNF02)")
    void solicitarSoDependeDoRepositorioEDaFila() {
        // RNF02 nao e sobre esta classe falhar: e o fato de solicitar() nao ter nenhuma
        // dependencia do ml-service (so repositorio + fila) que garante a aceitacao com o
        // ML fora do ar. Este teste documenta essa fronteira: nem o service nem suas portas
        // conhecem ClassificadorDeCompetencia ou qualquer cliente HTTP do ml-service.
        Treinamento salvo = service.solicitar("classificador-competencia");

        assertEquals(StatusTreinamento.PENDENTE, salvo.getStatus());
    }

    @Test
    @DisplayName("fila indisponivel propaga erro, mas a solicitacao PENDENTE ja foi persistida")
    void filaIndisponivelNaoDesfazOQueJaFoiPersistido() {
        publicador.falharNaProximaPublicacao = true;

        assertThrows(RuntimeException.class, () -> service.solicitar("classificador-competencia"));
        assertEquals(1, repositorio.listarTodos().size());
        assertEquals(StatusTreinamento.PENDENTE, repositorio.listarTodos().get(0).getStatus());
    }

    @Test
    @DisplayName("consultar um id inexistente lanca TreinamentoNaoEncontradoException")
    void consultarIdInexistenteLanca() {
        assertThrows(TreinamentoNaoEncontradoException.class, () -> service.consultar(999L));
    }

    @Test
    @DisplayName("listar devolve todas as solicitacoes")
    void listarDevolveTodas() {
        service.solicitar("modelo-a");
        service.solicitar("modelo-b");

        assertEquals(2, service.listar().size());
    }

    @Test
    @DisplayName("atualizarStatus aplica a transicao valida")
    void atualizarStatusAplicaTransicaoValida() {
        Treinamento salvo = service.solicitar("classificador-competencia");

        service.atualizarStatus(salvo.getId(), StatusTreinamento.EM_TREINAMENTO, null, null, null);
        service.atualizarStatus(salvo.getId(), StatusTreinamento.CONCLUIDO, "v2", 0.91, null);

        Treinamento atual = service.consultar(salvo.getId());
        assertEquals(StatusTreinamento.CONCLUIDO, atual.getStatus());
        assertEquals("v2", atual.getModeloVersao());
        assertEquals(0.91, atual.getAcuracia());
    }

    @Test
    @DisplayName("atualizarStatus ignora mensagem duplicada ou fora de ordem (idempotencia)")
    void atualizarStatusIgnoraDuplicadaOuForaDeOrdem() {
        Treinamento salvo = service.solicitar("classificador-competencia");
        service.atualizarStatus(salvo.getId(), StatusTreinamento.EM_TREINAMENTO, null, null, null);
        service.atualizarStatus(salvo.getId(), StatusTreinamento.CONCLUIDO, "v2", 0.91, null);

        service.atualizarStatus(salvo.getId(), StatusTreinamento.CONCLUIDO, "v9", 0.1, null); // duplicada
        service.atualizarStatus(salvo.getId(), StatusTreinamento.EM_TREINAMENTO, null, null, null); // fora de ordem

        Treinamento atual = service.consultar(salvo.getId());
        assertEquals(StatusTreinamento.CONCLUIDO, atual.getStatus());
        assertEquals("v2", atual.getModeloVersao());
    }

    @Test
    @DisplayName("atualizarStatus para id inexistente nao lanca (so loga e ignora)")
    void atualizarStatusParaIdInexistenteNaoLanca() {
        assertTrue(repositorio.listarTodos().isEmpty());
        service.atualizarStatus(999L, StatusTreinamento.CONCLUIDO, "v1", 0.9, null);
        assertTrue(repositorio.listarTodos().isEmpty());
    }

    record Publicacao(Long treinamentoId, String modelo, Instant solicitadoEm) {
    }

    private static final class PublicadorFalso implements PublicadorDeTreinamento {
        private final List<Publicacao> publicacoes = new ArrayList<>();
        private boolean falharNaProximaPublicacao = false;

        @Override
        public void publicarSolicitacao(Long treinamentoId, String modelo, Instant solicitadoEm) {
            if (falharNaProximaPublicacao) {
                falharNaProximaPublicacao = false;
                throw new IllegalStateException("fila indisponivel (simulado no teste)");
            }
            publicacoes.add(new Publicacao(treinamentoId, modelo, solicitadoEm));
        }
    }

    private static final class RepositorioEmMemoria implements TreinamentoRepositorio {
        private final java.util.Map<Long, Treinamento> dados = new java.util.LinkedHashMap<>();
        private final AtomicLong sequencia = new AtomicLong();

        @Override
        public Treinamento salvar(Treinamento treinamento) {
            Long id = treinamento.getId();
            if (id == null) {
                id = sequencia.incrementAndGet();
            }
            var estado = treinamento.estado();
            Treinamento persistido = Treinamento.reconstituir(new br.facens.gamificacao.treinamento.domain.EstadoDoTreinamento(
                    id, estado.modelo(), estado.status(), estado.modeloVersao(), estado.acuracia(),
                    estado.mensagem(), estado.criadoEm(), estado.atualizadoEm()));
            dados.put(id, persistido);
            return persistido;
        }

        @Override
        public Optional<Treinamento> buscarPorId(Long id) {
            return Optional.ofNullable(dados.get(id));
        }

        @Override
        public List<Treinamento> listarTodos() {
            return List.copyOf(dados.values());
        }
    }
}
