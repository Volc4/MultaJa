package br.ufpi.multaja.notificacoes.repository;

import br.ufpi.multaja.notificacoes.model.Notificacao;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface NotificacaoRepository extends JpaRepository<Notificacao, Long>, JpaSpecificationExecutor<Notificacao> {

    /** Listagem com filtros opcionais; já traz a contestação junto (evita uma consulta por item). */
    @Override
    @EntityGraph(attributePaths = "contestacao")
    List<Notificacao> findAll(Specification<Notificacao> filtros, Sort ordem);

    @EntityGraph(attributePaths = "contestacao")
    List<Notificacao> findByProprietarioId(Long proprietarioId, Sort ordem);

    /**
     * Busca travando a linha até o fim da transação (SELECT ... FOR UPDATE).
     * Impede que dois pedidos simultâneos contestem ou analisem a mesma notificação.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select n from Notificacao n where n.id = :id")
    Optional<Notificacao> buscarParaAtualizar(@Param("id") Long id);
}
