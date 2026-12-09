package br.ufpi.multaja.usuarios.security;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Configuração do JWT. O segredo vem da variável de ambiente JWT_SECRET e deve ser
 * o mesmo usado pelo gateway. HS256 exige pelo menos 256 bits (32 caracteres ASCII).
 */
@Validated
@ConfigurationProperties(prefix = "jwt")
public record JwtProperties(
        @NotBlank(message = "defina a variável de ambiente JWT_SECRET")
        @Size(min = 32, message = "JWT_SECRET deve ter pelo menos 32 caracteres")
        String secret,
        @Min(1) long expiracaoMinutos) {
}
