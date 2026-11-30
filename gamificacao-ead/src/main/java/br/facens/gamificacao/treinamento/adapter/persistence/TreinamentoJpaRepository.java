package br.facens.gamificacao.treinamento.adapter.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

public interface TreinamentoJpaRepository extends JpaRepository<TreinamentoJpaEntity, Long> {
}
