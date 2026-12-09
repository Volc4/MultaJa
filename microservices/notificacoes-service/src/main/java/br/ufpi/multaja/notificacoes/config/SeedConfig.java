package br.ufpi.multaja.notificacoes.config;

import br.ufpi.multaja.notificacoes.model.Contestacao;
import br.ufpi.multaja.notificacoes.model.Notificacao;
import br.ufpi.multaja.notificacoes.model.TipoInfracao;
import br.ufpi.multaja.notificacoes.repository.ContestacaoRepository;
import br.ufpi.multaja.notificacoes.repository.NotificacaoRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Notificações de exemplo, uma para cada cenário de teste. Unidades e proprietários
 * batem com os seeds dos outros serviços: unidades 1 e 2 → Maria (id 2); unidade 3 → João (id 3).
 */
@Configuration
@ConditionalOnProperty(name = "multaja.seed", havingValue = "true", matchIfMissing = true)
public class SeedConfig {

    private static final Logger log = LoggerFactory.getLogger(SeedConfig.class);

    @Bean
    CommandLineRunner seedNotificacoes(NotificacaoRepository notificacoes, ContestacaoRepository contestacoes,
                                       Clock relogio, TransactionTemplate transacao) {
        return args -> transacao.executeWithoutResult(status -> {
            if (notificacoes.count() > 0) {
                return;
            }
            LocalDateTime agora = LocalDateTime.now(relogio);
            LocalDate hoje = agora.toLocalDate();

            // 1. Pendente e dentro do prazo: Maria pode contestar
            notificacoes.save(new Notificacao(1L, "Bloco A - 101", 2L, TipoInfracao.BARULHO,
                    "Som alto após as 22h no sábado.", hoje.minusDays(2), agora.minusDays(1)));

            // 2. Pendente, mas o prazo de 5 dias expirou: a contestação será recusada (422)
            notificacoes.save(new Notificacao(2L, "Bloco A - 102", 2L, TipoInfracao.LIXO,
                    "Sacos de lixo deixados no corredor do 1º andar.", hoje.minusDays(12), agora.minusDays(10)));

            // 3. Contestada e aguardando a análise do administrador
            Notificacao contestada = notificacoes.save(new Notificacao(3L, "Bloco B - 201", 3L,
                    TipoInfracao.ANIMAIS, "Cachorro sem guia na área da piscina.", hoje.minusDays(3),
                    agora.minusDays(2)));
            Contestacao c3 = contestacoes.save(new Contestacao(contestada,
                    "O cachorro estava de coleira e guia; foi solto apenas por alguns segundos.",
                    agora.minusDays(1)));
            contestada.registrarContestacao(c3);

            // 4. Contestação rejeitada: notificação encerrada, com justificativa visível ao proprietário
            Notificacao encerrada = notificacoes.save(new Notificacao(3L, "Bloco B - 201", 3L,
                    TipoInfracao.ESTACIONAMENTO, "Carro estacionado na vaga de visitantes por dois dias.",
                    hoje.minusDays(21), agora.minusDays(20)));
            Contestacao c4 = contestacoes.save(new Contestacao(encerrada,
                    "A vaga não estava sinalizada como de visitantes.", agora.minusDays(19)));
            encerrada.registrarContestacao(c4);
            c4.rejeitar("As câmeras mostram a placa de sinalização no local desde janeiro.", agora.minusDays(18));

            log.info("Seed: {} notificações criadas", notificacoes.count());
        });
    }
}
