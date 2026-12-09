package br.ufpi.multaja.notificacoes;

import br.ufpi.multaja.notificacoes.client.UnidadesClientFallbackFactory;
import br.ufpi.multaja.notificacoes.exception.RecursoNaoEncontradoException;
import br.ufpi.multaja.notificacoes.exception.ServicoIndisponivelException;
import feign.FeignException;
import feign.Request;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import org.junit.jupiter.api.Test;

import java.net.ConnectException;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** O plano B do Circuit Breaker: 404 continua 404; qualquer falha do serviço vira 503. */
class UnidadesClientFallbackFactoryTests {

    final UnidadesClientFallbackFactory fabrica = new UnidadesClientFallbackFactory();

    @Test
    void unidadeInexistenteContinuaSendo404() {
        Request req = Request.create(Request.HttpMethod.GET, "/unidades/9", Map.of(), null,
                StandardCharsets.UTF_8, null);
        FeignException.NotFound naoEncontrado = new FeignException.NotFound("404", req, null, Map.of());

        assertThatThrownBy(() -> fabrica.create(naoEncontrado).buscarPorId(9L))
                .isInstanceOf(RecursoNaoEncontradoException.class);
    }

    @Test
    void servicoForaDoArViraServicoIndisponivel() {
        assertThatThrownBy(() -> fabrica.create(new ConnectException("Connection refused")).buscarPorId(1L))
                .isInstanceOf(ServicoIndisponivelException.class);
    }

    @Test
    void circuitoAbertoViraServicoIndisponivel() {
        CallNotPermittedException aberto = CallNotPermittedException
                .createCallNotPermittedException(CircuitBreaker.ofDefaults("unidades"));

        assertThatThrownBy(() -> fabrica.create(aberto).buscarPorId(1L))
                .isInstanceOf(ServicoIndisponivelException.class);
    }
}
