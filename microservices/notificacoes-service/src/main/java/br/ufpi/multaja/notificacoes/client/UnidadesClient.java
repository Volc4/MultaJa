package br.ufpi.multaja.notificacoes.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Cliente HTTP do unidades-service. O endereço não aparece aqui: o nome
 * "unidades-service" é resolvido pelo Eureka, com balanceamento entre as instâncias.
 * Cada chamada passa pelo Circuit Breaker (spring.cloud.openfeign.circuitbreaker.enabled).
 */
@FeignClient(name = "unidades-service", fallbackFactory = UnidadesClientFallbackFactory.class)
public interface UnidadesClient {

    @GetMapping("/unidades/{id}")
    UnidadeDTO buscarPorId(@PathVariable("id") Long id);
}
