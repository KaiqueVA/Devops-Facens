package br.facens.gamificacao.competencia.adapter.persistence;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ClassificacaoJpaRepository extends JpaRepository<ClassificacaoJpaEntity, Long> {

    Optional<ClassificacaoJpaEntity> findFirstByColaboradorIdOrderByClassificadaEmDescIdDesc(Long colaboradorId);
}
