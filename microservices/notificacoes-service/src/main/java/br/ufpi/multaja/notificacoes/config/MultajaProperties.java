package br.ufpi.multaja.notificacoes.config;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** Configurações do negócio (application.yml, prefixo "multaja"). */
@Validated
@ConfigurationProperties(prefix = "multaja")
public record MultajaProperties(@NotBlank String fusoHorario, @Min(1) int prazoContestacaoDias) {
}
