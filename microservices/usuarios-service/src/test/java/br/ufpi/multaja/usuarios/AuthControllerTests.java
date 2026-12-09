package br.ufpi.multaja.usuarios;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class AuthControllerTests {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper mapper;

    @Value("${jwt.secret}")
    private String segredo;

    private ResultActions login(String json) throws Exception {
        return mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON).content(json));
    }

    @Test
    void loginDoAdminGeraTokenComSubERole() throws Exception {
        String body = login("{\"email\":\"admin@multaja.com\",\"senha\":\"admin123\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tipo").value("Bearer"))
                .andExpect(jsonPath("$.usuario.perfil").value("ADMIN"))
                .andReturn().getResponse().getContentAsString();

        JsonNode json = mapper.readTree(body);
        Claims claims = Jwts.parser()
                .verifyWith(Keys.hmacShaKeyFor(segredo.getBytes(StandardCharsets.UTF_8)))
                .build()
                .parseSignedClaims(json.get("token").asText())
                .getPayload();

        assertThat(claims.getSubject()).isEqualTo(json.at("/usuario/id").asText());
        assertThat(claims.get("role", String.class)).isEqualTo("ADMIN");
        assertThat(claims.getExpiration()).isInTheFuture();
    }

    @Test
    void loginDoProprietarioIgnoraMaiusculasNoEmail() throws Exception {
        login("{\"email\":\"Maria@MultaJa.com\",\"senha\":\"maria123\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.usuario.perfil").value("PROPRIETARIO"));
    }

    @Test
    void senhaErradaRetorna401() throws Exception {
        login("{\"email\":\"admin@multaja.com\",\"senha\":\"errada\"}")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.mensagem").value("E-mail ou senha inválidos"));
    }

    @Test
    void emailInexistenteRetorna401() throws Exception {
        login("{\"email\":\"ninguem@multaja.com\",\"senha\":\"admin123\"}")
                .andExpect(status().isUnauthorized());
    }

    @Test
    void camposVaziosRetornam400() throws Exception {
        login("{\"email\":\"\",\"senha\":\"\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.email").exists())
                .andExpect(jsonPath("$.campos.senha").exists());
    }

    @Test
    void corpoAusenteRetorna400() throws Exception {
        login("").andExpect(status().isBadRequest());
    }
}
