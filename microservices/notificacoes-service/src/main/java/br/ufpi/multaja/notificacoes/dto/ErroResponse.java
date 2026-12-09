package br.ufpi.multaja.notificacoes.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.LocalDateTime;
import java.util.Map;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ErroResponse(LocalDateTime timestamp, int status, String erro, String mensagem, String caminho,
                           Map<String, String> campos) {
}
