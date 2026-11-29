package br.facens.gamificacao.competencia.adapter.persistence;

import br.facens.gamificacao.competencia.application.port.ClassificacaoRepositorio;
import br.facens.gamificacao.competencia.domain.Classificacao;
import java.util.Optional;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Adapter de saida: implementa a porta com Spring Data JPA (PostgreSQL no Docker, H2 nos testes). */
@Component
public class ClassificacaoRepositorioJpa implements ClassificacaoRepositorio {

    private final ClassificacaoJpaRepository jpa;

    public ClassificacaoRepositorioJpa(ClassificacaoJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    @Transactional
    public Classificacao salvar(Classificacao classificacao) {
        return jpa.save(ClassificacaoJpaEntity.de(classificacao)).paraDominio();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Classificacao> ultimaDo(Long colaboradorId) {
        return jpa.findFirstByColaboradorIdOrderByClassificadaEmDescIdDesc(colaboradorId)
                .map(ClassificacaoJpaEntity::paraDominio);
    }
}
