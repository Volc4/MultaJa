package br.ufpi.multaja.gateway;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Sobe o gateway inteiro (rotas, filtro JWT e CORS do application.yml) numa porta real
 * e faz requisições HTTP como um navegador faria.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class GatewayApplicationTests {

    static final String FRONTEND = "http://localhost:3000";

    @LocalServerPort
    int porta;

    final HttpClient http = HttpClient.newHttpClient();

    HttpResponse<String> enviar(String metodo, String caminho, String... headers) throws Exception {
        HttpRequest.Builder req = HttpRequest.newBuilder(URI.create("http://localhost:" + porta + caminho))
                .method(metodo, HttpRequest.BodyPublishers.noBody());
        for (int i = 0; i < headers.length; i += 2) {
            req.header(headers[i], headers[i + 1]);
        }
        return http.send(req.build(), HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void rotaProtegidaSemTokenRetorna401EmJson() throws Exception {
        HttpResponse<String> resp = enviar("GET", "/api/admin/notificacoes");

        assertThat(resp.statusCode()).isEqualTo(401);
        assertThat(resp.body()).contains("\"mensagem\"");
    }

    @Test
    void preflightDeCorsDoFrontendEhAceito() throws Exception {
        HttpResponse<String> resp = enviar("OPTIONS", "/api/admin/notificacoes",
                "Origin", FRONTEND,
                "Access-Control-Request-Method", "POST",
                "Access-Control-Request-Headers", "authorization,content-type");

        assertThat(resp.statusCode()).isEqualTo(200);
        assertThat(resp.headers().firstValue("Access-Control-Allow-Origin")).hasValue(FRONTEND);
    }

    @Test
    void origemDesconhecidaEhRecusada() throws Exception {
        HttpResponse<String> resp = enviar("OPTIONS", "/api/admin/notificacoes",
                "Origin", "http://site-malicioso.com",
                "Access-Control-Request-Method", "GET");

        assertThat(resp.statusCode()).isEqualTo(403);
    }

    @Test
    void erro401AindaLevaCabecalhoDeCorsParaOFrontendLer() throws Exception {
        HttpResponse<String> resp = enviar("GET", "/api/proprietario/notificacoes", "Origin", FRONTEND);

        assertThat(resp.statusCode()).isEqualTo(401);
        assertThat(resp.headers().firstValue("Access-Control-Allow-Origin")).hasValue(FRONTEND);
    }

    @Test
    void comTokenValidoMasServicoForaDoArRetorna503() throws Exception {
        String token = JwtAuthenticationFilterTests.token("1", "ADMIN");
        HttpResponse<String> resp = enviar("GET", "/api/admin/notificacoes", "Authorization", "Bearer " + token);

        // Passou pelo filtro; como não há instância do serviço registrada, o balanceador responde 503
        assertThat(resp.statusCode()).isEqualTo(503);
    }
}
