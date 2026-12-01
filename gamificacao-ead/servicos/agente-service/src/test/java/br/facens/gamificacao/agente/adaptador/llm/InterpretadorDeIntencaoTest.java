package br.facens.gamificacao.agente.adaptador.llm;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class InterpretadorDeIntencaoTest {

    final InterpretadorDeIntencao interpretador = new InterpretadorDeIntencao();

    InterpretadorDeIntencao.Intencao de(String mensagem, boolean gestor) {
        return interpretador.interpretar(mensagem, gestor).orElseThrow();
    }

    @Test
    @DisplayName("CT-INT-01 conclusao de curso extrai nome e media (com acento e virgula)")
    void conclusao() {
        assertThat(de("Concluí o curso Spring Boot com média 8,5", false))
                .isEqualTo(new InterpretadorDeIntencao.Intencao("proporConclusaoDeCurso",
                        Map.of("curso", "Spring Boot", "media", 8.5)));
        assertThat(de("terminei o curso de SQL, nota 7", false).argumentos())
                .containsEntry("curso", "SQL").containsEntry("media", 7.0);
        assertThat(de("Concluí o curso Introdução à IA com média 10", false).argumentos())
                .containsEntry("curso", "Introducao a IA").containsEntry("media", 10.0);
    }

    @Test
    @DisplayName("CT-INT-02 treino: pedir vira proposta; perguntar status vira consulta")
    void treino() {
        assertThat(de("quero treinar um novo modelo", true).ferramenta()).isEqualTo("proporSolicitacaoDeTreinamento");
        assertThat(de("qual o status dos treinamentos?", true).ferramenta()).isEqualTo("consultarTreinamentos");
    }

    @Test
    @DisplayName("CT-INT-03 competencia de outro colaborador so vira consulta de terceiro para o gestor")
    void competencia() {
        assertThat(de("nivel do colaborador 7", true))
                .isEqualTo(new InterpretadorDeIntencao.Intencao("consultarCompetenciaDeColaborador",
                        Map.of("colaboradorId", 7L)));
        assertThat(de("nivel do colaborador 7", false).ferramenta()).isEqualTo("consultarMinhaCompetencia");
    }

    @Test
    @DisplayName("CT-INT-04 ranking, recomendacao e pedido desconhecido")
    void outros() {
        assertThat(de("me mostre o ranking top 3", false))
                .isEqualTo(new InterpretadorDeIntencao.Intencao("consultarRanking", Map.of("tamanho", 3)));
        assertThat(de("o que devo estudar? me recomende", false).ferramenta()).isEqualTo("recomendarCursos");
        assertThat(interpretador.interpretar("bom dia", false)).isEmpty();
        assertThat(interpretador.interpretar("  ", false)).isEmpty();
    }
}
