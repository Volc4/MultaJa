package br.ufpi.multaja.notificacoes.exception;

/** Contestação duplicada ou já analisada (409). */
public class ConflitoException extends RuntimeException {

    public ConflitoException(String mensagem) {
        super(mensagem);
    }
}
