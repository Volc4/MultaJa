package br.ufpi.multaja.notificacoes.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** RF-P03 */
public record ContestarRequest(
        @NotBlank(message = "é obrigatório") @Size(max = 2000, message = "deve ter no máximo 2000 caracteres")
        String texto) {
}
