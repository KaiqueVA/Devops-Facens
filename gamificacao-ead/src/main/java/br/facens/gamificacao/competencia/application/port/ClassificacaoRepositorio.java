package br.facens.gamificacao.competencia.application.port;

import br.facens.gamificacao.competencia.domain.Classificacao;
import java.util.Optional;

/** Porta de persistencia do historico de classificacoes. */
public interface ClassificacaoRepositorio {

    Classificacao salvar(Classificacao classificacao);

    Optional<Classificacao> ultimaDo(Long colaboradorId);
}
