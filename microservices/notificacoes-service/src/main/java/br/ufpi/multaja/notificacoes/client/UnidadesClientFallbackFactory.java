package br.ufpi.multaja.notificacoes.client;

import br.ufpi.multaja.notificacoes.exception.RecursoNaoEncontradoException;
import br.ufpi.multaja.notificacoes.exception.ServicoIndisponivelException;
import feign.FeignException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

/**
 * Plano B quando a chamada ao unidades-service falha.
 * Numa operação de escrita não é seguro "inventar" dados da unidade:
 * o fallback falha rápido com uma mensagem clara (503), e nada é salvo.
 */
@Component
public class UnidadesClientFallbackFactory implements FallbackFactory<UnidadesClient> {

    private static final Logger log = LoggerFactory.getLogger(UnidadesClientFallbackFactory.class);

    @Override
    public UnidadesClient create(Throwable causa) {
        return id -> {
            // 404 do unidades-service é uma resposta válida: a unidade não existe
            if (causa instanceof FeignException.NotFound) {
                throw new RecursoNaoEncontradoException("Unidade " + id + " não encontrada");
            }
            log.warn("unidades-service indisponível ao buscar a unidade {}: {}", id, causa.toString());
            throw new ServicoIndisponivelException(
                    "O serviço de unidades está indisponível no momento. Tente novamente em instantes.");
        };
    }
}
