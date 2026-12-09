package br.ufpi.multaja.notificacoes.controller;

import br.ufpi.multaja.notificacoes.dto.AceitarContestacaoRequest;
import br.ufpi.multaja.notificacoes.dto.NotificacaoResponse;
import br.ufpi.multaja.notificacoes.dto.NovaNotificacaoRequest;
import br.ufpi.multaja.notificacoes.dto.RejeitarContestacaoRequest;
import br.ufpi.multaja.notificacoes.dto.TipoInfracaoResponse;
import br.ufpi.multaja.notificacoes.model.StatusNotificacao;
import br.ufpi.multaja.notificacoes.service.ContestacaoService;
import br.ufpi.multaja.notificacoes.service.NotificacaoService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;

/** Rotas do administrador. O gateway só deixa chegar aqui quem tem perfil ADMIN. */
@RestController
@RequestMapping("/admin")
public class AdminNotificacaoController {

    private final NotificacaoService notificacaoService;
    private final ContestacaoService contestacaoService;

    public AdminNotificacaoController(NotificacaoService notificacaoService, ContestacaoService contestacaoService) {
        this.notificacaoService = notificacaoService;
        this.contestacaoService = contestacaoService;
    }

    /** RF-A02 */
    @PostMapping("/notificacoes")
    public ResponseEntity<NotificacaoResponse> registrar(@Valid @RequestBody NovaNotificacaoRequest req) {
        NotificacaoResponse criada = notificacaoService.registrar(req);
        return ResponseEntity.created(URI.create("/admin/notificacoes/" + criada.id())).body(criada);
    }

    /** RF-A03 */
    @GetMapping("/notificacoes")
    public List<NotificacaoResponse> listar(@RequestParam(required = false) Long unidadeId,
                                            @RequestParam(required = false) StatusNotificacao status) {
        return notificacaoService.listarTodas(unidadeId, status);
    }

    /** RF-A04 */
    @GetMapping("/notificacoes/{id}")
    public NotificacaoResponse detalhar(@PathVariable Long id) {
        return notificacaoService.detalhar(id);
    }

    /** RF-A05: aceitar (o corpo com justificativa é opcional) */
    @PostMapping("/notificacoes/{id}/contestacao/aceitar")
    public NotificacaoResponse aceitar(@PathVariable Long id,
                                       @Valid @RequestBody(required = false) AceitarContestacaoRequest req) {
        return contestacaoService.aceitar(id, req == null ? null : req.justificativa());
    }

    /** RF-A05: rejeitar (justificativa obrigatória) */
    @PostMapping("/notificacoes/{id}/contestacao/rejeitar")
    public NotificacaoResponse rejeitar(@PathVariable Long id, @Valid @RequestBody RejeitarContestacaoRequest req) {
        return contestacaoService.rejeitar(id, req.justificativa());
    }

    /** Apoio ao formulário de nova notificação */
    @GetMapping("/tipos-infracao")
    public List<TipoInfracaoResponse> tipos() {
        return notificacaoService.listarTipos();
    }
}
