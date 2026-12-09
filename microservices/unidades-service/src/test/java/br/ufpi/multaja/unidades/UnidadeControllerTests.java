package br.ufpi.multaja.unidades;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class UnidadeControllerTests {

    @Autowired
    private MockMvc mvc;

    @Test
    void listaUnidadesDoSeed() throws Exception {
        mvc.perform(get("/unidades"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].identificacao").value("Bloco A - 101"));
    }

    @Test
    void buscaUnidadeExistente() throws Exception {
        mvc.perform(get("/unidades/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.proprietarioId").value(2));
    }

    @Test
    void unidadeInexistenteRetorna404() throws Exception {
        mvc.perform(get("/unidades/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void idInvalidoRetorna400() throws Exception {
        mvc.perform(get("/unidades/abc"))
                .andExpect(status().isBadRequest());
    }
}
