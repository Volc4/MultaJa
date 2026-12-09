package br.ufpi.multaja.usuarios.config;

import br.ufpi.multaja.usuarios.model.Perfil;
import br.ufpi.multaja.usuarios.model.Usuario;
import br.ufpi.multaja.usuarios.repository.UsuarioRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;

/**
 * Seed dos usuários. A ordem de inserção define os IDs, que precisam bater com o seed
 * do unidades-service: 1 = admin, 2 = Maria (2 unidades), 3 = João (1 unidade).
 */
@Configuration
public class SeedConfig {

    private static final Logger log = LoggerFactory.getLogger(SeedConfig.class);

    @Bean
    CommandLineRunner seedUsuarios(UsuarioRepository repository, PasswordEncoder encoder) {
        return args -> {
            if (repository.count() > 0) {
                return;
            }
            repository.saveAll(List.of(
                    new Usuario("Síndico", "admin@multaja.com", encoder.encode("admin123"), Perfil.ADMIN),
                    new Usuario("Maria Souza", "maria@multaja.com", encoder.encode("maria123"), Perfil.PROPRIETARIO),
                    new Usuario("João Lima", "joao@multaja.com", encoder.encode("joao123"), Perfil.PROPRIETARIO)));
            log.info("Seed: {} usuários criados", repository.count());
        };
    }
}
