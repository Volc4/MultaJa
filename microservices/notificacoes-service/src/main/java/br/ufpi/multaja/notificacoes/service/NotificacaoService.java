package br.ufpi.multaja.notificacoes.service;

import br.ufpi.multaja.notificacoes.client.UnidadeDTO;
import br.ufpi.multaja.notificacoes.client.UnidadesClient;
import br.ufpi.multaja.notificacoes.config.MultajaProperties;
import br.ufpi.multaja.notificacoes.dto.NotificacaoResponse;
import br.ufpi.multaja.notificacoes.dto.NovaNotificacaoRequest;
import br.ufpi.multaja.notificacoes.dto.TipoInfracaoResponse;
import br.ufpi.multaja.notificacoes.exception.RecursoNaoEncontradoException;
import br.ufpi.multaja.notificacoes.model.Notificacao;
import br.ufpi.multaja.notificacoes.model.StatusNotificacao;
import br.ufpi.multaja.notificacoes.model.TipoInfracao;
import br.ufpi.multaja.notificacoes.repository.NotificacaoRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

import static br.ufpi.multaja.notificacoes.repository.NotificacaoFiltros.comStatus;
import static br.ufpi.multaja.notificacoes.repository.NotificacaoFiltros.daUnidade;

/** Registro e consultas de notificações: RF-A02, A03, A04, P02 e P04. */
@Service
@Transactional(readOnly = true)
public class NotificacaoService {

    private static final Sort MAIS_RECENTES_PRIMEIRO = Sort.by(Sort.Direction.DESC, "dataRegistro");

    private final NotificacaoRepository repository;
    private final UnidadesClient unidadesClient;
    private final Clock relogio;
    private final int diasDePrazo;

    public NotificacaoService(NotificacaoRepository repository, UnidadesClient unidadesClient, Clock relogio,
                              MultajaProperties props) {
        this.repository = repository;
        this.unidadesClient = unidadesClient;
        this.relogio = relogio;
        this.diasDePrazo = props.prazoContestacaoDias();
    }

    /**
     * RF-A02. A unidade é consultada no unidades-service (Feign + Circuit Breaker):
     * se não existir → 404; se o serviço estiver fora do ar → 503 e nada é salvo.
     */
    @Transactional
    public NotificacaoResponse registrar(NovaNotificacaoRequest req) {
        UnidadeDTO unidade = unidadesClient.buscarPorId(req.unidadeId());

        Notificacao notificacao = new Notificacao(
                unidade.id(),
                unidade.identificacao(),
                unidade.proprietarioId(),   // dono da unidade no momento do registro
                req.tipoInfracao(),
                req.descricao().trim(),
                req.dataOcorrencia(),
                LocalDateTime.now(relogio));
        return paraResposta(repository.save(notificacao));
    }

    /** RF-A03. Filtros opcionais e combináveis. */
    public List<NotificacaoResponse> listarTodas(Long unidadeId, StatusNotificacao status) {
        return repository.findAll(daUnidade(unidadeId).and(comStatus(status)), MAIS_RECENTES_PRIMEIRO).stream()
                .map(this::paraResposta)
                .toList();
    }

    /** RF-A04. */
    public NotificacaoResponse detalhar(Long id) {
        return paraResposta(buscar(id));
    }

    /** RF-P02. Só as notificações das unidades do proprietário logado. */
    public List<NotificacaoResponse> listarDoProprietario(Long proprietarioId) {
        return repository.findByProprietarioId(proprietarioId, MAIS_RECENTES_PRIMEIRO).stream()
                .map(this::paraResposta)
                .toList();
    }

    /** RF-P04. Notificação de outro proprietário responde 404, sem revelar que existe. */
    public NotificacaoResponse detalharDoProprietario(Long id, Long proprietarioId) {
        Notificacao notificacao = buscar(id);
        if (!notificacao.pertenceA(proprietarioId)) {
            throw naoEncontrada(id);
        }
        return paraResposta(notificacao);
    }

    public List<TipoInfracaoResponse> listarTipos() {
        return Arrays.stream(TipoInfracao.values()).map(TipoInfracaoResponse::from).toList();
    }

    private Notificacao buscar(Long id) {
        return repository.findById(id).orElseThrow(() -> naoEncontrada(id));
    }

    static RecursoNaoEncontradoException naoEncontrada(Long id) {
        return new RecursoNaoEncontradoException("Notificação " + id + " não encontrada");
    }

    NotificacaoResponse paraResposta(Notificacao notificacao) {
        return NotificacaoResponse.from(notificacao, LocalDateTime.now(relogio), diasDePrazo);
    }
}
