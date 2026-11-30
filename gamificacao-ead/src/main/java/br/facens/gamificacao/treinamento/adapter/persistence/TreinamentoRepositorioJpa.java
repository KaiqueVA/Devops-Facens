package br.facens.gamificacao.treinamento.adapter.persistence;

import br.facens.gamificacao.treinamento.application.port.TreinamentoRepositorio;
import br.facens.gamificacao.treinamento.domain.Treinamento;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Adapter de saida: implementa a porta com Spring Data JPA (PostgreSQL no Docker, H2 nos testes). */
@Component
public class TreinamentoRepositorioJpa implements TreinamentoRepositorio {

    private final TreinamentoJpaRepository jpa;

    public TreinamentoRepositorioJpa(TreinamentoJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    @Transactional
    public Treinamento salvar(Treinamento treinamento) {
        TreinamentoJpaEntity salvo = jpa.save(TreinamentoJpaEntity.de(treinamento.estado()));
        return Treinamento.reconstituir(salvo.estado());
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Treinamento> buscarPorId(Long id) {
        return jpa.findById(id).map(e -> Treinamento.reconstituir(e.estado()));
    }

    @Override
    @Transactional(readOnly = true)
    public List<Treinamento> listarTodos() {
        return jpa.findAll().stream().map(e -> Treinamento.reconstituir(e.estado())).toList();
    }
}
