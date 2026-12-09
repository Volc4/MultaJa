package br.ufpi.multaja.notificacoes.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;

/**
 * Fonte única de "agora". Usar um Clock (em vez de LocalDateTime.now() solto) fixa o fuso
 * de Brasília mesmo com o container em UTC, e permite simular datas nos testes.
 */
@Configuration
@EnableConfigurationProperties(MultajaProperties.class)
public class RelogioConfig {

    @Bean
    Clock relogio(MultajaProperties props) {
        return Clock.system(ZoneId.of(props.fusoHorario()));
    }
}
