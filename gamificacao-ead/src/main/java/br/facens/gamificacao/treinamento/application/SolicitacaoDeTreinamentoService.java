package br.facens.gamificacao.treinamento.application;

import br.facens.gamificacao.treinamento.application.port.PublicadorDeTreinamento;
import br.facens.gamificacao.treinamento.application.port.TreinamentoRepositorio;
import br.facens.gamificacao.treinamento.domain.StatusTreinamento;
import br.facens.gamificacao.treinamento.domain.Treinamento;
import java.time.Clock;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * RF05/RNF02 - acompanhar o treino de modelos sem bloquear o pedido no ml-service (ADR-008).
 *
 * <p>Fluxo: {@link #solicitar} grava PENDENTE e publica na fila antes de responder - o
 * ml-service pode estar fora, a solicitacao e aceita do mesmo jeito. {@link #atualizarStatus}
 * aplica o status que o consumidor de status recebeu da fila, descartando reentregas e
 * mensagens fora de ordem (idempotencia no dominio, {@link Treinamento#atualizarStatus}).</p>
 */
@Service
public class SolicitacaoDeTreinamentoService {

    private static final Logger LOG = LoggerFactory.getLogger(SolicitacaoDeTreinamentoService.class);

    private final TreinamentoRepositorio repositorio;
    private final PublicadorDeTreinamento publicador;
    private final Clock relogio;

    @Autowired
    public SolicitacaoDeTreinamentoService(TreinamentoRepositorio repositorio, PublicadorDeTreinamento publicador) {
        this(repositorio, publicador, Clock.systemUTC());
    }

    public SolicitacaoDeTreinamentoService(TreinamentoRepositorio repositorio, PublicadorDeTreinamento publicador,
                                           Clock relogio) {
        this.repositorio = repositorio;
        this.publicador = publicador;
        this.relogio = relogio;
    }

    public Treinamento solicitar(String modelo) {
        Treinamento salvo = repositorio.salvar(new Treinamento(modelo, relogio.instant()));
        publicador.publicarSolicitacao(salvo.getId(), salvo.getModelo(), salvo.getCriadoEm());
        return salvo;
    }

    public Treinamento consultar(Long id) {
        return repositorio.buscarPorId(id).orElseThrow(() -> new TreinamentoNaoEncontradoException(id));
    }

    public List<Treinamento> listar() {
        return repositorio.listarTodos();
    }

    public void atualizarStatus(Long id, StatusTreinamento novoStatus, String modeloVersao, Double acuracia,
                                String mensagem) {
        Optional<Treinamento> existente = repositorio.buscarPorId(id);
        if (existente.isEmpty()) {
            LOG.warn("Status {} recebido para treinamento inexistente: {}", novoStatus, id);
            return;
        }
        Treinamento treinamento = existente.get();
        boolean aplicou = treinamento.atualizarStatus(novoStatus, modeloVersao, acuracia, mensagem,
                relogio.instant());
        if (aplicou) {
            repositorio.salvar(treinamento);
        } else {
            LOG.info("Status {} ignorado para o treinamento {} (atual: {})", novoStatus, id,
                    treinamento.getStatus());
        }
    }
}
