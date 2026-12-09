package br.ufpi.multaja.gateway;

import br.ufpi.multaja.gateway.security.JwtAuthenticationFilter;
import br.ufpi.multaja.gateway.security.JwtProperties;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

/** Regras de segurança do gateway (README, seções 6 e 8). */
class JwtAuthenticationFilterTests {

    static final String SEGREDO = "segredo-de-teste-com-mais-de-32-caracteres";

    final JwtAuthenticationFilter filtro = new JwtAuthenticationFilter(new JwtProperties(SEGREDO));

    /** Guarda a requisição que chegou ao próximo elo (o serviço), se chegou. */
    final AtomicReference<ServerHttpRequest> repassada = new AtomicReference<>();
    final GatewayFilterChain proximo = exchange -> {
        repassada.set(exchange.getRequest());
        return Mono.empty();
    };

    static String token(String id, String perfil, String segredo, Instant expira) {
        return Jwts.builder().subject(id).claim("role", perfil).expiration(Date.from(expira))
                .signWith(Keys.hmacShaKeyFor(segredo.getBytes(StandardCharsets.UTF_8))).compact();
    }

    static String token(String id, String perfil) {
        return token(id, perfil, SEGREDO, Instant.now().plusSeconds(600));
    }

    ServerWebExchange executar(MockServerHttpRequest.BaseBuilder<?> req) {
        MockServerWebExchange exchange = MockServerWebExchange.from(req);
        filtro.filter(exchange, proximo).block();
        return exchange;
    }

    @Test
    void loginEhPublicoEDescartaHeadersForjados() {
        executar(MockServerHttpRequest.post("/api/auth/login").header("X-User-Id", "1"));

        assertThat(repassada.get()).isNotNull();
        assertThat(repassada.get().getHeaders().get("X-User-Id")).isNull();
    }

    @Test
    void semTokenRetorna401() {
        ServerWebExchange ex = executar(MockServerHttpRequest.get("/api/admin/notificacoes"));

        assertThat(ex.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(repassada.get()).isNull();
    }

    @Test
    void tokenAdulteradoRetorna401() {
        String falso = token("1", "ADMIN", "outro-segredo-qualquer-com-mais-de-32-chars", Instant.now().plusSeconds(60));
        ServerWebExchange ex = executar(MockServerHttpRequest.get("/api/admin/notificacoes")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + falso));

        assertThat(ex.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void tokenExpiradoRetorna401() {
        String expirado = token("1", "ADMIN", SEGREDO, Instant.now().minusSeconds(60));
        ServerWebExchange ex = executar(MockServerHttpRequest.get("/api/admin/notificacoes")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + expirado));

        assertThat(ex.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void proprietarioNaRotaDeAdminRetorna403() {
        ServerWebExchange ex = executar(MockServerHttpRequest.get("/api/admin/notificacoes")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token("2", "PROPRIETARIO")));

        assertThat(ex.getResponse().getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(repassada.get()).isNull();
    }

    @Test
    void adminNaRotaDeProprietarioRetorna403() {
        ServerWebExchange ex = executar(MockServerHttpRequest.get("/api/proprietario/notificacoes")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token("1", "ADMIN")));

        assertThat(ex.getResponse().getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void tokenValidoRepassaIdentidadeSobrescrevendoOCliente() {
        executar(MockServerHttpRequest.get("/api/proprietario/notificacoes")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token("2", "PROPRIETARIO"))
                .header("X-User-Id", "3")              // tentativa de se passar pelo João
                .header("X-User-Role", "ADMIN"));

        assertThat(repassada.get().getHeaders().get("X-User-Id")).containsExactly("2");
        assertThat(repassada.get().getHeaders().get("X-User-Role")).containsExactly("PROPRIETARIO");
    }
}
