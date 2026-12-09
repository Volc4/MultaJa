package br.ufpi.multaja.notificacoes;

import br.ufpi.multaja.notificacoes.client.UnidadesClient;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

/** O seed cria um exemplo de cada cenário, coerente com os seeds dos outros serviços. */
@SpringBootTest(properties = {"multaja.seed=true", "spring.datasource.url=jdbc:h2:mem:seed;DB_CLOSE_DELAY=-1"})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SeedTests {

    @Autowired
    MockMvc mvc;

    @MockitoBean
    UnidadesClient unidadesClient;

    @Test
    void seedTemOsQuatroCenarios() throws Exception {
        mvc.perform(get("/proprietario/notificacoes").header("X-User-Id", 2))
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].podeContestar").value(true))     // registrada há 1 dia
                .andExpect(jsonPath("$[1].prazoExpirado").value(true));   // registrada há 10 dias
        mvc.perform(get("/proprietario/notificacoes").header("X-User-Id", 3))
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].contestacao.status").value("AGUARDANDO_ANALISE"))
                .andExpect(jsonPath("$[1].status").value("ENCERRADA"))
                .andExpect(jsonPath("$[1].contestacao.status").value("REJEITADA"));
    }
}
