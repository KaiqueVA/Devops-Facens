package br.facens.gamificacao.agente.dominio;

import java.time.Instant;
import java.util.Map;
import java.util.Objects;

/**
 * Acao que o agente quer executar e que so roda com a autorizacao do usuario (RF04).
 *
 * <p>Regras: so o dono decide; so uma decisao por proposta; depois de decidida, nao volta a pendente.
 */
public final class Proposta {

    private final long id;
    private final Long usuarioId;
    private final Papel papel;
    private final TipoDeAcao acao;
    private final Map<String, Object> parametros;
    private final String descricao;
    private final Instant criadaEm;
    private StatusProposta status = StatusProposta.PENDENTE_APROVACAO;
    private Instant decididaEm;
    private String resultado;

    public Proposta(long id, Sessao autor, TipoDeAcao acao, Map<String, Object> parametros, String descricao,
                    Instant criadaEm) {
        this.id = id;
        this.usuarioId = autor.usuarioId();
        this.papel = autor.papel();
        this.acao = Objects.requireNonNull(acao);
        this.parametros = Map.copyOf(parametros);
        this.descricao = Objects.requireNonNull(descricao);
        this.criadaEm = Objects.requireNonNull(criadaEm);
    }

    public boolean pertenceA(Sessao sessao) {
        return usuarioId.equals(sessao.usuarioId()) && papel == sessao.papel();
    }

    /** Marca como aprovada (o executor chama {@link #registrarExecucao} logo em seguida). */
    public synchronized void aprovar(Sessao quem, Instant quando) {
        exigirDono(quem);
        exigirPendente();
        this.decididaEm = quando;
        this.status = StatusProposta.APROVADA;
    }

    public synchronized void registrarExecucao(boolean sucesso, String resultado) {
        if (status != StatusProposta.APROVADA) {
            throw new IllegalStateException("so proposta aprovada pode ser executada");
        }
        this.status = sucesso ? StatusProposta.EXECUTADA : StatusProposta.FALHOU;
        this.resultado = resultado;
    }

    public synchronized void recusar(Sessao quem, Instant quando) {
        exigirDono(quem);
        exigirPendente();
        this.status = StatusProposta.RECUSADA;
        this.decididaEm = quando;
        this.resultado = "recusada pelo usuario";
    }

    private void exigirDono(Sessao quem) {
        if (!pertenceA(quem)) {
            // mesmo erro de "nao existe": nao revela a outro usuario que a proposta existe
            throw new PropostaNaoEncontradaException(id);
        }
    }

    private void exigirPendente() {
        if (status != StatusProposta.PENDENTE_APROVACAO) {
            throw new PropostaJaDecididaException(id, status);
        }
    }

    public long id() { return id; }
    public Long usuarioId() { return usuarioId; }
    public Papel papel() { return papel; }
    public TipoDeAcao acao() { return acao; }
    public Map<String, Object> parametros() { return parametros; }
    public String descricao() { return descricao; }
    public Instant criadaEm() { return criadaEm; }
    public synchronized StatusProposta status() { return status; }
    public synchronized Instant decididaEm() { return decididaEm; }
    public synchronized String resultado() { return resultado; }
}
