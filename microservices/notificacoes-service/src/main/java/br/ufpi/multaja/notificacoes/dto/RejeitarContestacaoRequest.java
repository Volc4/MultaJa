package br.ufpi.multaja.notificacoes.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** RF-A05 (rejeição). A justificativa é obrigatória: sem ela → 400. */
public record RejeitarContestacaoRequest(
        @NotBlank(message = "é obrigatória para rejeitar")
        @Size(max = 2000, message = "deve ter no máximo 2000 caracteres")
        String justificativa) {
}
