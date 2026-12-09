package br.ufpi.multaja.gateway.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.time.Instant;

/**
 * Ponto único de segurança. Roda em toda requisição que passa pelo gateway:
 *  1. libera o login;
 *  2. exige um JWT válido (senão 401);
 *  3. confere o perfil exigido pela rota (senão 403);
 *  4. repassa a identidade aos serviços nos headers X-User-Id e X-User-Role,
 *     sempre SOBRESCREVENDO o que o cliente tenha enviado (impede falsificação).
 * O gateway é reativo (WebFlux), por isso é um GlobalFilter e devolve Mono, e não um OncePerRequestFilter.
 */
@Component
public class JwtAuthenticationFilter implements GlobalFilter, Ordered {

    public static final String USER_ID = "X-User-Id";
    public static final String USER_ROLE = "X-User-Role";

    private static final String LOGIN = "/api/auth/login";
    private static final String PREFIXO_ADMIN = "/api/admin/";
    private static final String PREFIXO_PROPRIETARIO = "/api/proprietario/";

    private final JwtParser parser;

    public JwtAuthenticationFilter(JwtProperties props) {
        this.parser = Jwts.parser()
                .verifyWith(Keys.hmacShaKeyFor(props.secret().getBytes(StandardCharsets.UTF_8)))
                .build();
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String caminho = request.getPath().value();

        // Pré-voo de CORS do navegador não leva token
        if (request.getMethod() == HttpMethod.OPTIONS) {
            return chain.filter(exchange);
        }

        // 1. Rota pública: segue, mas sem nenhum X-User-* vindo do cliente
        if (caminho.equals(LOGIN)) {
            return chain.filter(comIdentidade(exchange, null, null));
        }

        // 2. Token obrigatório e válido
        String header = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (header == null || !header.startsWith("Bearer ")) {
            return erro(exchange, HttpStatus.UNAUTHORIZED, "Token ausente. Faça login.");
        }
        Claims claims;
        try {
            claims = parser.parseSignedClaims(header.substring("Bearer ".length()).trim()).getPayload();
        } catch (ExpiredJwtException e) {
            return erro(exchange, HttpStatus.UNAUTHORIZED, "Sessão expirada. Faça login novamente.");
        } catch (JwtException | IllegalArgumentException e) {
            return erro(exchange, HttpStatus.UNAUTHORIZED, "Token inválido.");
        }

        String usuarioId = claims.getSubject();
        String perfil = claims.get("role", String.class);
        if (usuarioId == null || perfil == null) {
            return erro(exchange, HttpStatus.UNAUTHORIZED, "Token inválido.");
        }

        // 3. Controle por perfil
        String perfilExigido = perfilExigido(caminho);
        if (perfilExigido != null && !perfilExigido.equals(perfil)) {
            return erro(exchange, HttpStatus.FORBIDDEN, "Seu perfil não tem permissão para acessar este recurso.");
        }

        // 4. Repassa a identidade extraída do token
        return chain.filter(comIdentidade(exchange, usuarioId, perfil));
    }

    static String perfilExigido(String caminho) {
        if (caminho.startsWith(PREFIXO_ADMIN)) {
            return "ADMIN";
        }
        if (caminho.startsWith(PREFIXO_PROPRIETARIO)) {
            return "PROPRIETARIO";
        }
        return null;
    }

    private static ServerWebExchange comIdentidade(ServerWebExchange exchange, String usuarioId, String perfil) {
        ServerHttpRequest req = exchange.getRequest().mutate()
                .headers(h -> {
                    h.remove(USER_ID);
                    h.remove(USER_ROLE);
                    if (usuarioId != null) {
                        h.set(USER_ID, usuarioId);
                        h.set(USER_ROLE, perfil);
                    }
                })
                .build();
        return exchange.mutate().request(req).build();
    }

    private static Mono<Void> erro(ServerWebExchange exchange, HttpStatus status, String mensagem) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(status);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        String json = """
                {"timestamp":"%s","status":%d,"erro":"%s","mensagem":"%s","caminho":"%s"}"""
                .formatted(Instant.now(), status.value(), status.getReasonPhrase(), mensagem,
                        exchange.getRequest().getPath().value());
        DataBuffer corpo = response.bufferFactory().wrap(json.getBytes(StandardCharsets.UTF_8));
        return response.writeWith(Mono.just(corpo));
    }

    /** Antes do roteamento e dos demais filtros. */
    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE + 10;
    }
}
