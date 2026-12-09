package br.ufpi.multaja.notificacoes.dto;

import br.ufpi.multaja.notificacoes.model.Notificacao;
import br.ufpi.multaja.notificacoes.model.StatusNotificacao;
import br.ufpi.multaja.notificacoes.model.TipoInfracao;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Notificação como a API devolve. Além dos dados gravados, traz campos calculados
 * que as telas usam: o prazo de contestação, se ele expirou e se ainda dá para contestar.
 */
public record NotificacaoResponse(
        Long id,
        Long unidadeId,
        String identificacaoUnidade,
        Long proprietarioId,
        TipoInfracao tipoInfracao,
        String tipoInfracaoDescricao,
        String descricao,
        LocalDate dataOcorrencia,
        LocalDateTime dataRegistro,
        StatusNotificacao status,
        LocalDateTime prazoContestacao,
        boolean prazoExpirado,
        boolean podeContestar,
        boolean possuiContestacaoAberta,
        ContestacaoResponse contestacao) {

    public static NotificacaoResponse from(Notificacao n, LocalDateTime agora, int diasDePrazo) {
        boolean expirado = n.prazoExpirado(agora, diasDePrazo);
        boolean podeContestar = n.getStatus() == StatusNotificacao.PENDENTE
                && n.getContestacao() == null
                && !expirado;
        return new NotificacaoResponse(
                n.getId(),
                n.getUnidadeId(),
                n.getIdentificacaoUnidade(),
                n.getProprietarioId(),
                n.getTipoInfracao(),
                n.getTipoInfracao().getDescricao(),
                n.getDescricao(),
                n.getDataOcorrencia(),
                n.getDataRegistro(),
                n.getStatus(),
                n.prazoContestacao(diasDePrazo),
                expirado,
                podeContestar,
                n.possuiContestacaoAberta(),
                ContestacaoResponse.from(n.getContestacao()));
    }
}
