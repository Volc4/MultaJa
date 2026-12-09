package br.ufpi.multaja.notificacoes.dto;

import jakarta.validation.constraints.Size;

/** RF-A05 (aceite). A justificativa é opcional no aceite. */
public record AceitarContestacaoRequest(
        @Size(max = 2000, message = "deve ter no máximo 2000 caracteres") String justificativa) {
}
