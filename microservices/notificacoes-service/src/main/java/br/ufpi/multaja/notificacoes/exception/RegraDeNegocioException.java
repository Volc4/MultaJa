package br.ufpi.multaja.notificacoes.exception;

/** Prazo expirado ou status inválido para a operação (422). */
public class RegraDeNegocioException extends RuntimeException {

    public RegraDeNegocioException(String mensagem) {
        super(mensagem);
    }
}
