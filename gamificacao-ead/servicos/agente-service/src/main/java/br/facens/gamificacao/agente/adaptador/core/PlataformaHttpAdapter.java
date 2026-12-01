package br.facens.gamificacao.agente.adaptador.core;

import br.facens.gamificacao.agente.aplicacao.porta.PlataformaGamificacao;
import br.facens.gamificacao.agente.dominio.Sessao;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.http.HttpClient;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

/**
 * Chama a plataforma pelo gateway ({@code AGENTE_PLATAFORMA_URL}, padrao http://gateway:9000) com o
 * JWT do usuario: as regras do RNF03 (papel, dono, mascaramento) valem tambem para o agente.
 * Timeout em toda chamada (regra comum da AF): conexao 1 s, resposta 5 s.
 */
@Component
class PlataformaHttpAdapter implements PlataformaGamificacao {

    private final RestClient http;
    private final ObjectMapper json;

    PlataformaHttpAdapter(@Value("${agente.plataforma.url}") String url,
                          @Value("${agente.plataforma.timeout-conexao-ms:1000}") long conexaoMs,
                          @Value("${agente.plataforma.timeout-resposta-ms:5000}") long respostaMs,
                          ObjectMapper json) {
        HttpClient cliente = HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(conexaoMs))
                .version(HttpClient.Version.HTTP_1_1)
                .build();
        JdkClientHttpRequestFactory fabrica = new JdkClientHttpRequestFactory(cliente);
        fabrica.setReadTimeout(Duration.ofMillis(respostaMs));
        this.http = RestClient.builder().baseUrl(url).requestFactory(fabrica).build();
        this.json = json;
    }

    @Override
    public String get(String caminho, Sessao sessao) {
        return executar(() -> http.get().uri(caminho)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + sessao.token())
                .accept(MediaType.APPLICATION_JSON)
                .retrieve().body(String.class));
    }

    @Override
    public String post(String caminho, Object corpo, Sessao sessao) {
        return executar(() -> http.post().uri(caminho)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + sessao.token())
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON)
                .body(corpo)
                .retrieve().body(String.class));
    }

    private String executar(java.util.function.Supplier<String> chamada) {
        try {
            return chamada.get();
        } catch (RestClientResponseException e) {
            throw new PlataformaRecusouException(e.getStatusCode().value(), mensagemDeErro(e.getResponseBodyAsString()));
        } catch (ResourceAccessException e) {
            throw new PlataformaIndisponivelException("plataforma indisponivel", e);
        }
    }

    /** Usa o campo "erro" das respostas da plataforma; nunca repassa corpo inteiro. */
    private String mensagemDeErro(String corpo) {
        try {
            JsonNode no = json.readTree(corpo);
            if (no.hasNonNull("erro")) {
                return no.get("erro").asText();
            }
            if (no.hasNonNull("error")) {
                return no.get("error").asText();
            }
        } catch (Exception ignorada) {
            // corpo nao e JSON
        }
        return "sem detalhes";
    }
}
