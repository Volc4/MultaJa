package br.ufpi.multaja.notificacoes.exception;

/** Serviço dependente indisponível, via Circuit Breaker (503). */
public class ServicoIndisponivelException extends RuntimeException {

    public ServicoIndisponivelException(String mensagem) {
        super(mensagem);
    }
}
