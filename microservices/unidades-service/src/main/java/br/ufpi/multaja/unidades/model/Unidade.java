package br.ufpi.multaja.unidades.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "unidades")
public class Unidade {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String identificacao;

    /** ID do usuário no usuarios-service. Sem FK: o banco é de outro serviço. */
    @Column(nullable = false)
    private Long proprietarioId;

    protected Unidade() {
        // exigido pelo JPA
    }

    public Unidade(String identificacao, Long proprietarioId) {
        this.identificacao = identificacao;
        this.proprietarioId = proprietarioId;
    }

    public Long getId() {
        return id;
    }

    public String getIdentificacao() {
        return identificacao;
    }

    public Long getProprietarioId() {
        return proprietarioId;
    }
}
