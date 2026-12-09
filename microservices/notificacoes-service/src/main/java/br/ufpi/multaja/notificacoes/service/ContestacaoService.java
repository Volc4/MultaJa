package br.ufpi.multaja.notificacoes.service;

import br.ufpi.multaja.notificacoes.config.MultajaProperties;
import br.ufpi.multaja.notificacoes.dto.NotificacaoResponse;
import br.ufpi.multaja.notificacoes.exception.ConflitoException;
import br.ufpi.multaja.notificacoes.exception.RegraDeNegocioException;
import br.ufpi.multaja.notificacoes.model.Contestacao;
import br.ufpi.multaja.notificacoes.model.Notificacao;
import br.ufpi.multaja.notificacoes.model.StatusNotificacao;
import br.ufpi.multaja.notificacoes.repository.ContestacaoRepository;
import br.ufpi.multaja.notificacoes.repository.NotificacaoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;

/**
 * Contestar (RF-P03) e responder contestação (RF-A05).
 * Cada operação altera a contestação e a notificação juntas, numa única transação:
 * ou as duas mudanças são gravadas, ou nenhuma.
 */
@Service
public class ContestacaoService {

    private final NotificacaoRepository notificacaoRepository;
    private final ContestacaoRepository contestacaoRepository;
    private final NotificacaoService notificacaoService;
    private final Clock relogio;
    private final int diasDePrazo;

    public ContestacaoService(NotificacaoRepository notificacaoRepository,
                              ContestacaoRepository contestacaoRepository,
                              NotificacaoService notificacaoService, Clock relogio, MultajaProperties props) {
        this.notificacaoRepository = notificacaoRepository;
        this.contestacaoRepository = contestacaoRepository;
        this.notificacaoService = notificacaoService;
        this.relogio = relogio;
        this.diasDePrazo = props.prazoContestacaoDias();
    }

    /** RF-P03. As verificações seguem a ordem do README (seção 4). */
    @Transactional
    public NotificacaoResponse contestar(Long notificacaoId, Long proprietarioId, String texto) {
        LocalDateTime agora = LocalDateTime.now(relogio);

        // 1. Precisa ser do proprietário logado. Senão, 404 (não revela que existe).
        Notificacao notificacao = notificacaoRepository.buscarParaAtualizar(notificacaoId)
                .filter(n -> n.pertenceA(proprietarioId))
                .orElseThrow(() -> NotificacaoService.naoEncontrada(notificacaoId));

        // 2. Notificação encerrada não aceita mais nada → 422
        if (notificacao.getStatus() == StatusNotificacao.ENCERRADA) {
            throw new RegraDeNegocioException("A notificação está encerrada e não pode mais ser contestada");
        }
        // 3. No máximo uma contestação por notificação → 409
        if (notificacao.getContestacao() != null) {
            throw new ConflitoException("Esta notificação já foi contestada");
        }
        // 4. Só notificações pendentes → 422
        if (notificacao.getStatus() != StatusNotificacao.PENDENTE) {
            throw new RegraDeNegocioException("Só é possível contestar notificações com status Pendente");
        }
        // 5. Dentro do prazo contado a partir do registro → 422
        if (notificacao.prazoExpirado(agora, diasDePrazo)) {
            throw new RegraDeNegocioException("O prazo de contestação (" + diasDePrazo
                    + " dias após o registro) expirou");
        }

        // 6. Salva a contestação e muda a notificação para CONTESTADA, na mesma transação
        Contestacao contestacao = contestacaoRepository.save(new Contestacao(notificacao, texto.trim(), agora));
        notificacao.registrarContestacao(contestacao);
        return notificacaoService.paraResposta(notificacao);
    }

    /** RF-A05 (aceitar). Contestação → ACEITA; notificação → ENCERRADA. */
    @Transactional
    public NotificacaoResponse aceitar(Long notificacaoId, String justificativa) {
        Contestacao contestacao = contestacaoAguardandoAnalise(notificacaoId);
        contestacao.aceitar(semEspacos(justificativa), LocalDateTime.now(relogio));
        return notificacaoService.paraResposta(contestacao.getNotificacao());
    }

    /** RF-A05 (rejeitar). Justificativa obrigatória; contestação → REJEITADA; notificação → ENCERRADA. */
    @Transactional
    public NotificacaoResponse rejeitar(Long notificacaoId, String justificativa) {
        String texto = semEspacos(justificativa);
        if (texto == null) {
            throw new IllegalArgumentException("A justificativa é obrigatória para rejeitar");
        }
        Contestacao contestacao = contestacaoAguardandoAnalise(notificacaoId);
        contestacao.rejeitar(texto, LocalDateTime.now(relogio));
        return notificacaoService.paraResposta(contestacao.getNotificacao());
    }

    private Contestacao contestacaoAguardandoAnalise(Long notificacaoId) {
        Notificacao notificacao = notificacaoRepository.buscarParaAtualizar(notificacaoId)
                .orElseThrow(() -> NotificacaoService.naoEncontrada(notificacaoId));
        Contestacao contestacao = notificacao.getContestacao();
        if (contestacao == null) {
            throw new RegraDeNegocioException("Esta notificação não possui contestação para analisar");
        }
        if (!contestacao.aguardandoAnalise()) {
            throw new ConflitoException("Esta contestação já foi analisada");
        }
        return contestacao;
    }

    private static String semEspacos(String texto) {
        return texto == null || texto.isBlank() ? null : texto.trim();
    }
}
