package br.ufpi.multaja.unidades.config;

import br.ufpi.multaja.unidades.model.Unidade;
import br.ufpi.multaja.unidades.repository.UnidadeRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * Seed das unidades. Os IDs de proprietário precisam bater com o seed do usuarios-service:
 * id 1 = administrador, id 2 = proprietário com 2 unidades, id 3 = proprietário com 1 unidade.
 */
@Configuration
public class SeedConfig {

    private static final Logger log = LoggerFactory.getLogger(SeedConfig.class);

    @Bean
    CommandLineRunner seedUnidades(UnidadeRepository repository) {
        return args -> {
            if (repository.count() > 0) {
                return;
            }
            repository.saveAll(List.of(
                    new Unidade("Bloco A - 101", 2L),
                    new Unidade("Bloco A - 102", 2L),
                    new Unidade("Bloco B - 201", 3L)));
            log.info("Seed: {} unidades criadas", repository.count());
        };
    }
}
