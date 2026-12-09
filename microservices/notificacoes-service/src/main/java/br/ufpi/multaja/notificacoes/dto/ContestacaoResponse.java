package br.ufpi.multaja.notificacoes.dto;

import br.ufpi.multaja.notificacoes.model.Contestacao;
import br.ufpi.multaja.notificacoes.model.StatusContestacao;

import java.time.LocalDateTime;

public record ContestacaoResponse(Long id, String texto, LocalDateTime dataEnvio, StatusContestacao status,
                                  String justificativaAdmin, LocalDateTime dataAnalise) {

    public static ContestacaoResponse from(Contestacao c) {
        if (c == null) {
            return null;
        }
        return new ContestacaoResponse(c.getId(), c.getTexto(), c.getDataEnvio(), c.getStatus(),
                c.getJustificativaAdmin(), c.getDataAnalise());
    }
}
