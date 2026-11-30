package br.facens.gamificacao.treinamento.adapter.persistence;

import br.facens.gamificacao.treinamento.domain.EstadoDoTreinamento;
import br.facens.gamificacao.treinamento.domain.StatusTreinamento;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "treinamento")
public class TreinamentoJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String modelo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatusTreinamento status;

    @Column(name = "modelo_versao", length = 30)
    private String modeloVersao;

    private Double acuracia;

    @Column(length = 500)
    private String mensagem;

    @Column(name = "criado_em", nullable = false)
    private Instant criadoEm;

    @Column(name = "atualizado_em", nullable = false)
    private Instant atualizadoEm;

    protected TreinamentoJpaEntity() {
        // JPA
    }

    static TreinamentoJpaEntity de(EstadoDoTreinamento e) {
        TreinamentoJpaEntity entidade = new TreinamentoJpaEntity();
        entidade.id = e.id();
        entidade.modelo = e.modelo();
        entidade.status = e.status();
        entidade.modeloVersao = e.modeloVersao();
        entidade.acuracia = e.acuracia();
        entidade.mensagem = e.mensagem();
        entidade.criadoEm = e.criadoEm();
        entidade.atualizadoEm = e.atualizadoEm();
        return entidade;
    }

    EstadoDoTreinamento estado() {
        return new EstadoDoTreinamento(id, modelo, status, modeloVersao, acuracia, mensagem, criadoEm, atualizadoEm);
    }
}
