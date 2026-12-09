package br.ufpi.multaja.notificacoes.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

@Entity
@Table(name = "contestacoes")
public class Contestacao {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** unique = true garante, no banco, no máximo uma contestação por notificação. */
    @OneToOne(optional = false)
    @JoinColumn(name = "notificacao_id", nullable = false, unique = true)
    private Notificacao notificacao;

    @Column(nullable = false, length = 2000)
    private String texto;

    @Column(nullable = false)
    private LocalDateTime dataEnvio;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatusContestacao status;

    @Column(length = 2000)
    private String justificativaAdmin;

    private LocalDateTime dataAnalise;

    protected Contestacao() {
        // exigido pelo JPA
    }

    public Contestacao(Notificacao notificacao, String texto, LocalDateTime dataEnvio) {
        this.notificacao = notificacao;
        this.texto = texto;
        this.dataEnvio = dataEnvio;
        this.status = StatusContestacao.AGUARDANDO_ANALISE;
    }

    public boolean aguardandoAnalise() {
        return status == StatusContestacao.AGUARDANDO_ANALISE;
    }

    public void aceitar(String justificativa, LocalDateTime agora) {
        analisar(StatusContestacao.ACEITA, justificativa, agora);
    }

    public void rejeitar(String justificativa, LocalDateTime agora) {
        analisar(StatusContestacao.REJEITADA, justificativa, agora);
    }

    private void analisar(StatusContestacao resultado, String justificativa, LocalDateTime agora) {
        this.status = resultado;
        this.justificativaAdmin = justificativa;
        this.dataAnalise = agora;
        this.notificacao.encerrar();
    }

    public Long getId() {
        return id;
    }

    public Notificacao getNotificacao() {
        return notificacao;
    }

    public String getTexto() {
        return texto;
    }

    public LocalDateTime getDataEnvio() {
        return dataEnvio;
    }

    public StatusContestacao getStatus() {
        return status;
    }

    public String getJustificativaAdmin() {
        return justificativaAdmin;
    }

    public LocalDateTime getDataAnalise() {
        return dataAnalise;
    }
}
