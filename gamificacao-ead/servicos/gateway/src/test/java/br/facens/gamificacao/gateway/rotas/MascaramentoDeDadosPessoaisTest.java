package br.facens.gamificacao.gateway.rotas;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Regra de mascaramento sem Spring (RNF03, protecao de dados). */
class MascaramentoDeDadosPessoaisTest {

    private final MascaramentoDeDadosPessoais mascaramento = new MascaramentoDeDadosPessoais(new ObjectMapper());

    @Test
    @DisplayName("CT-MSK-01 e-mail e CPF de outro usuario sao mascarados; os do proprio usuario ficam")
    void mascaraSoOsDeOutros() {
        String corpo = """
                [{"alunoId":1,"email":"ana@teste.com","cpf":"111.222.333-44"},
                 {"alunoId":2,"email":"bruno@teste.com","cpf":"55566677788"}]""";

        String resultado = mascaramento.mascarar(corpo, 1L);

        assertThat(resultado)
                .contains("\"ana@teste.com\"", "\"111.222.333-44\"")
                .contains("\"b***@teste.com\"", "\"***.***.***-88\"")
                .doesNotContain("bruno@teste.com", "55566677788");
    }

    @Test
    @DisplayName("CT-MSK-02 dono por alunoId, colaboradorId ou id; sem dono identificavel mascara")
    void identificaODono() {
        assertThat(mascaramento.mascarar("{\"id\":7,\"email\":\"x@a.com\"}", 7L)).contains("x@a.com");
        assertThat(mascaramento.mascarar("{\"colaboradorId\":7,\"email\":\"x@a.com\"}", 8L)).contains("x***@a.com");
        assertThat(mascaramento.mascarar("{\"email\":\"x@a.com\"}", 7L)).contains("x***@a.com");
        assertThat(mascaramento.mascarar("{\"id\":7,\"email\":\"x@a.com\"}", null)).contains("x***@a.com");
    }

    @Test
    @DisplayName("CT-MSK-03 objetos aninhados tambem sao mascarados")
    void aninhados() {
        String corpo = "{\"pagina\":0,\"itens\":[{\"alunoId\":3,\"email\":\"carla@teste.com\"}]}";
        assertThat(mascaramento.mascarar(corpo, 1L)).contains("c***@teste.com").doesNotContain("carla@");
    }

    @Test
    @DisplayName("CT-MSK-04 corpo que nao e JSON, vazio ou sem dado pessoal volta igual")
    void naoMexeNoQueNaoPrecisa() {
        assertThat(mascaramento.mascarar("<html>bruno@teste.com</html>", 1L)).isEqualTo("<html>bruno@teste.com</html>");
        assertThat(mascaramento.mascarar("", 1L)).isEmpty();
        assertThat(mascaramento.mascarar("{quebrado", 1L)).isEqualTo("{quebrado");
        String semDado = "{\"posicao\":1,\"moedas\":3}";
        assertThat(mascaramento.mascarar(semDado, 1L)).isSameAs(semDado);
    }

    @Test
    @DisplayName("CT-MSK-05 mascaras de e-mail, CPF e identificador de log")
    void mascaras() {
        assertThat(MascaramentoDeDadosPessoais.mascararEmail("maria.silva@empresa.com")).isEqualTo("m***@empresa.com");
        assertThat(MascaramentoDeDadosPessoais.mascararEmail("semarroba")).isEqualTo("s***");
        assertThat(MascaramentoDeDadosPessoais.mascararCpf("123.456.789-09")).isEqualTo("***.***.***-09");
        assertThat(MascaramentoDeDadosPessoais.mascararIdentificador("gestor")).isEqualTo("g***");
        assertThat(MascaramentoDeDadosPessoais.mascararIdentificador(null)).isEqualTo("-");
    }
}
