package br.ufpi.multaja.gateway.security;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** O mesmo segredo do usuarios-service, vindo da variável de ambiente JWT_SECRET. */
@Validated
@ConfigurationProperties(prefix = "jwt")
public record JwtProperties(
        @NotBlank(message = "defina a variável de ambiente JWT_SECRET")
        @Size(min = 32, message = "JWT_SECRET deve ter pelo menos 32 caracteres")
        String secret) {
}
