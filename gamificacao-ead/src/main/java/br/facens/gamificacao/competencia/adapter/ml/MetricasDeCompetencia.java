package br.facens.gamificacao.competencia.adapter.ml;

import br.facens.gamificacao.competencia.application.ClassificacaoService;
import io.micrometer.core.instrument.FunctionCounter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.binder.MeterBinder;
import org.springframework.stereotype.Component;

/**
 * Evidencia do ADR-007 em producao. Exportado como:
 * competencia_classificacoes_total{origem="ml|ultima_classificacao|indisponivel"} e
 * competencia_cache_total{resultado="acerto|falha"}.
 * A latencia (p95 do RNF01) vem do histograma padrao http_server_requests_seconds.
 */
@Component
public class MetricasDeCompetencia implements MeterBinder {

    private final ClassificacaoService service;
    private final MlHttpAdapter adapter;

    public MetricasDeCompetencia(ClassificacaoService service, MlHttpAdapter adapter) {
        this.service = service;
        this.adapter = adapter;
    }

    @Override
    public void bindTo(MeterRegistry registro) {
        String descricao = "Classificacoes de competencia entregues, por origem (ADR-007)";
        FunctionCounter.builder("competencia.classificacoes", service, ClassificacaoService::getClassificacoesPeloMl)
                .description(descricao).tag("origem", "ml").register(registro);
        FunctionCounter.builder("competencia.classificacoes", service, ClassificacaoService::getClassificacoesDegradadas)
                .description(descricao).tag("origem", "ultima_classificacao").register(registro);
        FunctionCounter.builder("competencia.classificacoes", service,
                        ClassificacaoService::getClassificacoesIndisponiveis)
                .description(descricao).tag("origem", "indisponivel").register(registro);
        FunctionCounter.builder("competencia.cache", adapter, MlHttpAdapter::getCacheAcertos)
                .description("Consultas ao cache de classificacoes (ADR-007)").tag("resultado", "acerto")
                .register(registro);
        FunctionCounter.builder("competencia.cache", adapter, MlHttpAdapter::getCacheFalhas)
                .description("Consultas ao cache de classificacoes (ADR-007)").tag("resultado", "falha")
                .register(registro);
    }
}
