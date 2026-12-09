package br.ufpi.multaja.notificacoes.client;

/** Formato da resposta do unidades-service (GET /unidades/{id}). */
public record UnidadeDTO(Long id, String identificacao, Long proprietarioId) {
}
