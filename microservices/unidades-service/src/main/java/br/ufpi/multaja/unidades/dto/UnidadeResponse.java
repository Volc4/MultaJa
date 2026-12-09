package br.ufpi.multaja.unidades.dto;

import br.ufpi.multaja.unidades.model.Unidade;

public record UnidadeResponse(Long id, String identificacao, Long proprietarioId) {

    public static UnidadeResponse from(Unidade unidade) {
        return new UnidadeResponse(unidade.getId(), unidade.getIdentificacao(), unidade.getProprietarioId());
    }
}
