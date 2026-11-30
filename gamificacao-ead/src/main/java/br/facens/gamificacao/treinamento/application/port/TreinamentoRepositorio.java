package br.facens.gamificacao.treinamento.application.port;

import br.facens.gamificacao.treinamento.domain.Treinamento;
import java.util.List;
import java.util.Optional;

/** Porta de persistencia das solicitacoes de treino. */
public interface TreinamentoRepositorio {

    Treinamento salvar(Treinamento treinamento);

    Optional<Treinamento> buscarPorId(Long id);

    List<Treinamento> listarTodos();
}
