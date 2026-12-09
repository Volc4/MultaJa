package br.ufpi.multaja.unidades.repository;

import br.ufpi.multaja.unidades.model.Unidade;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UnidadeRepository extends JpaRepository<Unidade, Long> {
}
