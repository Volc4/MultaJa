package br.ufpi.multaja.notificacoes.controller;

import br.ufpi.multaja.notificacoes.dto.ContestarRequest;
import br.ufpi.multaja.notificacoes.dto.NotificacaoResponse;
import br.ufpi.multaja.notificacoes.service.ContestacaoService;
import br.ufpi.multaja.notificacoes.service.NotificacaoService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Rotas do proprietário. O id do usuário NUNCA vem do corpo ou da URL:
 * o gateway extrai do token JWT e repassa no header X-User-Id.
 */
@RestController
@RequestMapping("/proprietario/notificacoes")
public class ProprietarioNotificacaoController {

    static final String USUARIO = "X-User-Id";

    private final NotificacaoService notificacaoService;
    private final ContestacaoService contestacaoService;

    public ProprietarioNotificacaoController(NotificacaoService notificacaoService,
                                             ContestacaoService contestacaoService) {
        this.notificacaoService = notificacaoService;
        this.contestacaoService = contestacaoService;
    }

    /** RF-P02 */
    @GetMapping
    public List<NotificacaoResponse> listar(@RequestHeader(USUARIO) Long usuarioId) {
        return notificacaoService.listarDoProprietario(usuarioId);
    }

    /** RF-P04 */
    @GetMapping("/{id}")
    public NotificacaoResponse detalhar(@RequestHeader(USUARIO) Long usuarioId, @PathVariable Long id) {
        return notificacaoService.detalharDoProprietario(id, usuarioId);
    }

    /** RF-P03 */
    @PostMapping("/{id}/contestacao")
    @ResponseStatus(HttpStatus.CREATED)
    public NotificacaoResponse contestar(@RequestHeader(USUARIO) Long usuarioId, @PathVariable Long id,
                                         @Valid @RequestBody ContestarRequest req) {
        return contestacaoService.contestar(id, usuarioId, req.texto());
    }
}
