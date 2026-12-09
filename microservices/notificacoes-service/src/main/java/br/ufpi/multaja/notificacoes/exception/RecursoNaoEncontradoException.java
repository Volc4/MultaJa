package br.ufpi.multaja.notificacoes.exception;

/** Recurso inexistente ou de outro proprietário (404). */
public class RecursoNaoEncontradoException extends RuntimeException {

    public RecursoNaoEncontradoException(String mensagem) {
        super(mensagem);
    }
}
