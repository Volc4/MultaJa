package br.ufpi.multaja.unidades.service;

import br.ufpi.multaja.unidades.dto.UnidadeResponse;
import br.ufpi.multaja.unidades.exception.RecursoNaoEncontradoException;
import br.ufpi.multaja.unidades.repository.UnidadeRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class UnidadeService {

    private final UnidadeRepository repository;

    public UnidadeService(UnidadeRepository repository) {
        this.repository = repository;
    }

    public List<UnidadeResponse> listar() {
        return repository.findAll(Sort.by("identificacao")).stream()
                .map(UnidadeResponse::from)
                .toList();
    }

    public UnidadeResponse buscarPorId(Long id) {
        return repository.findById(id)
                .map(UnidadeResponse::from)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Unidade " + id + " não encontrada"));
    }
}
