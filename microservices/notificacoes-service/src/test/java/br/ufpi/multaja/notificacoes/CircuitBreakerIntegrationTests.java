package br.ufpi.multaja.notificacoes;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Exercita o Feign + Circuit Breaker de verdade, com a configuração do application.yml.
 * Um servidor HTTP falso faz o papel do unidades-service:
 * unidade 1 existe, unidade 9 não existe (404) e unidade 500 simula o serviço quebrado.
 */
@SpringBootTest(properties = "multaja.seed=false")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CircuitBreakerIntegrationTests {

    static final HttpServer unidadesFalso = iniciarUnidadesFalso();

    @DynamicPropertySource
    static void apontarParaUnidadesFalso(DynamicPropertyRegistry registro) {
        // Sem Eureka nos testes: o nome "unidades-service" é resolvido por esta lista fixa
        registro.add("spring.cloud.discovery.client.simple.instances.unidades-service[0].uri",
                () -> "http://localhost:" + unidadesFalso.getAddress().getPort());
    }

    @AfterAll
    static void pararServidor() {
        unidadesFalso.stop(0);
    }

    @Autowired
    MockMvc mvc;

    ResultActions registrar(long unidadeId) throws Exception {
        String json = """
                {"unidadeId": %d, "tipoInfracao": "LIXO", "descricao": "Lixo no corredor", "dataOcorrencia": "%s"}
                """.formatted(unidadeId, LocalDate.now());
        return mvc.perform(post("/admin/notificacoes").contentType(MediaType.APPLICATION_JSON).content(json));
    }

    @Test
    void unidadeExistenteRegistraComDadosVindosDoOutroServico() throws Exception {
        registrar(1).andExpect(status().isCreated())
                .andExpect(jsonPath("$.identificacaoUnidade").value("Bloco A - 101"))
                .andExpect(jsonPath("$.proprietarioId").value(2));
    }

    @Test
    void unidadeInexistenteRetorna404ENao503() throws Exception {
        registrar(9).andExpect(status().isNotFound());
    }

    @Test
    void falhaDoUnidadesServiceRetorna503() throws Exception {
        registrar(500).andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.mensagem").value(org.hamcrest.Matchers.containsString("indisponível")));
    }

    private static HttpServer iniciarUnidadesFalso() {
        try {
            HttpServer servidor = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            servidor.createContext("/unidades/", troca -> {
                String id = troca.getRequestURI().getPath().substring("/unidades/".length());
                int status;
                String corpo;
                switch (id) {
                    case "1" -> {
                        status = 200;
                        corpo = "{\"id\":1,\"identificacao\":\"Bloco A - 101\",\"proprietarioId\":2}";
                    }
                    case "500" -> {
                        status = 500;
                        corpo = "{\"erro\":\"falha interna\"}";
                    }
                    default -> {
                        status = 404;
                        corpo = "{\"mensagem\":\"Unidade não encontrada\"}";
                    }
                }
                byte[] bytes = corpo.getBytes(StandardCharsets.UTF_8);
                troca.getResponseHeaders().add("Content-Type", "application/json");
                troca.sendResponseHeaders(status, bytes.length);
                try (OutputStream saida = troca.getResponseBody()) {
                    saida.write(bytes);
                }
            });
            servidor.start();
            return servidor;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
