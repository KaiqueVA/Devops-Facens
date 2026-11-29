package br.facens.gamificacao.competencia.adapter.persistence;

import br.facens.gamificacao.competencia.domain.Classificacao;
import br.facens.gamificacao.competencia.domain.NivelDeCompetencia;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import java.time.Instant;

/** Historico de classificacoes. O indice atende "ultima classificacao do colaborador". */
@Entity
@Table(name = "classificacao_competencia",
        indexes = @Index(name = "idx_classificacao_colaborador", columnList = "colaborador_id, classificada_em"))
public class ClassificacaoJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "colaborador_id", nullable = false)
    private Long colaboradorId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private NivelDeCompetencia nivel;

    @Column(nullable = false)
    private double confianca;

    @Column(name = "modelo_versao", nullable = false, length = 30)
    private String modeloVersao;

    @Column(name = "classificada_em", nullable = false)
    private Instant classificadaEm;

    protected ClassificacaoJpaEntity() {
        // JPA
    }

    static ClassificacaoJpaEntity de(Classificacao c) {
        ClassificacaoJpaEntity e = new ClassificacaoJpaEntity();
        e.colaboradorId = c.colaboradorId();
        e.nivel = c.nivel();
        e.confianca = c.confianca();
        e.modeloVersao = c.modeloVersao();
        e.classificadaEm = c.classificadaEm();
        return e;
    }

    Classificacao paraDominio() {
        return new Classificacao(colaboradorId, nivel, confianca, modeloVersao, classificadaEm);
    }
}
