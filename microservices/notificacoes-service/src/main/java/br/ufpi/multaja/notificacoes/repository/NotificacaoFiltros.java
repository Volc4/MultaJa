package br.ufpi.multaja.notificacoes.repository;

import br.ufpi.multaja.notificacoes.model.Notificacao;
import br.ufpi.multaja.notificacoes.model.StatusNotificacao;
import org.springframework.data.jpa.domain.Specification;

/** Filtros opcionais e combináveis da listagem do administrador (RF-A03). */
public final class NotificacaoFiltros {

    private NotificacaoFiltros() {
    }

    public static Specification<Notificacao> daUnidade(Long unidadeId) {
        return (raiz, consulta, cb) -> unidadeId == null ? null : cb.equal(raiz.get("unidadeId"), unidadeId);
    }

    public static Specification<Notificacao> comStatus(StatusNotificacao status) {
        return (raiz, consulta, cb) -> status == null ? null : cb.equal(raiz.get("status"), status);
    }
}
