package br.ufpi.multaja.notificacoes.dto;

import br.ufpi.multaja.notificacoes.model.TipoInfracao;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/** RF-A02. O proprietário não vem aqui: é copiado da unidade. */
public record NovaNotificacaoRequest(
        @NotNull(message = "é obrigatória") Long unidadeId,
        @NotNull(message = "é obrigatório") TipoInfracao tipoInfracao,
        @NotBlank(message = "é obrigatória") @Size(max = 1000, message = "deve ter no máximo 1000 caracteres")
        String descricao,
        @NotNull(message = "é obrigatória") @PastOrPresent(message = "não pode estar no futuro")
        LocalDate dataOcorrencia) {
}
