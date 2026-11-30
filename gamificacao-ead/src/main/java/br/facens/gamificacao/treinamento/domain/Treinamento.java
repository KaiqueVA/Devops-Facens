package br.facens.gamificacao.treinamento.domain;

import java.time.Instant;

/**
 * Raiz do agregado. RF05 - o colaborador acompanha o andamento de uma solicitacao de
 * treino (PENDENTE -&gt; EM_TREINAMENTO -&gt; CONCLUIDO|FALHOU).
 *
 * <p>Dominio puro (ADR-002/ADR-008): nao conhece Spring, RabbitMQ nem JPA. A persistencia
 * acontece fora daqui, pela porta {@code TreinamentoRepositorio}, usando
 * {@link EstadoDoTreinamento} como fotografia do agregado.</p>
 */
public class Treinamento {

    private Long id;
    private String modelo;
    private StatusTreinamento status;
    private String modeloVersao;
    private Double acuracia;
    private String mensagem;
    private Instant criadoEm;
    private Instant atualizadoEm;

    private Treinamento() {
        // usado apenas por reconstituir()
    }

    public Treinamento(String modelo, Instant agora) {
        if (modelo == null || modelo.isBlank()) {
            throw new TreinamentoInvalidoException("modelo e obrigatorio");
        }
        this.modelo = modelo.trim();
        this.status = StatusTreinamento.PENDENTE;
        this.criadoEm = agora;
        this.atualizadoEm = agora;
    }

    public static Treinamento reconstituir(EstadoDoTreinamento estado) {
        Treinamento t = new Treinamento();
        t.id = estado.id();
        t.modelo = estado.modelo();
        t.status = estado.status();
        t.modeloVersao = estado.modeloVersao();
        t.acuracia = estado.acuracia();
        t.mensagem = estado.mensagem();
        t.criadoEm = estado.criadoEm();
        t.atualizadoEm = estado.atualizadoEm();
        return t;
    }

    /**
     * RNF02/idempotencia: um status so e aceito se for estritamente posterior ao atual
     * ({@link StatusTreinamento#ordem()}). Isso descarta tanto a reentrega do mesmo status
     * (fila com "pelo menos uma vez") quanto um status atrasado chegando fora de ordem
     * (ex.: EM_TREINAMENTO depois de CONCLUIDO). Retorna se a mudanca foi aplicada.
     */
    public boolean atualizarStatus(StatusTreinamento novo, String modeloVersao, Double acuracia, String mensagem,
                                   Instant agora) {
        if (novo == null || novo.ordem() <= this.status.ordem()) {
            return false;
        }
        this.status = novo;
        if (modeloVersao != null) {
            this.modeloVersao = modeloVersao;
        }
        if (acuracia != null) {
            this.acuracia = acuracia;
        }
        if (mensagem != null) {
            this.mensagem = mensagem;
        }
        this.atualizadoEm = agora;
        return true;
    }

    public EstadoDoTreinamento estado() {
        return new EstadoDoTreinamento(id, modelo, status, modeloVersao, acuracia, mensagem, criadoEm, atualizadoEm);
    }

    public Long getId() {
        return id;
    }

    public String getModelo() {
        return modelo;
    }

    public StatusTreinamento getStatus() {
        return status;
    }

    public String getModeloVersao() {
        return modeloVersao;
    }

    public Double getAcuracia() {
        return acuracia;
    }

    public String getMensagem() {
        return mensagem;
    }

    public Instant getCriadoEm() {
        return criadoEm;
    }

    public Instant getAtualizadoEm() {
        return atualizadoEm;
    }
}
