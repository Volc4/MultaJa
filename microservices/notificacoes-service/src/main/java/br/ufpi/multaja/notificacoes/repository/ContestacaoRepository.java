package br.ufpi.multaja.notificacoes.repository;

import br.ufpi.multaja.notificacoes.model.Contestacao;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ContestacaoRepository extends JpaRepository<Contestacao, Long> {
}
