package br.ufpi.multaja.notificacoes.dto;

import br.ufpi.multaja.notificacoes.model.TipoInfracao;

/** Opções do select "tipo de infração" no formulário do administrador. */
public record TipoInfracaoResponse(TipoInfracao codigo, String descricao) {

    public static TipoInfracaoResponse from(TipoInfracao tipo) {
        return new TipoInfracaoResponse(tipo, tipo.getDescricao());
    }
}
