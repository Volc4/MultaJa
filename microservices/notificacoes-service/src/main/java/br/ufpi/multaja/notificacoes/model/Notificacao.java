package br.ufpi.multaja.notificacoes.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "notificacoes")
public class Notificacao {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Referência ao unidades-service. Sem FK: o banco é de outro serviço. */
    @Column(nullable = false)
    private Long unidadeId;

    /** Cópia da identificação, para listar sem depender do unidades-service. */
    @Column(nullable = false)
    private String identificacaoUnidade;

    /** Dono da unidade no momento do registro (copiado do unidades-service). */
    @Column(nullable = false)
    private Long proprietarioId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private TipoInfracao tipoInfracao;

    @Column(nullable = false, length = 1000)
    private String descricao;

    /** Quando a infração aconteceu (informada pelo administrador). */
    @Column(nullable = false)
    private LocalDate dataOcorrencia;

    /** Quando a notificação foi registrada. Base do prazo de contestação. */
    @Column(nullable = false)
    private LocalDateTime dataRegistro;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatusNotificacao status;

    /** Lado inverso da relação 1–0..1. Quem guarda a chave é a Contestacao. */
    @OneToOne(mappedBy = "notificacao")
    private Contestacao contestacao;

    protected Notificacao() {
        // exigido pelo JPA
    }

    public Notificacao(Long unidadeId, String identificacaoUnidade, Long proprietarioId, TipoInfracao tipoInfracao,
                       String descricao, LocalDate dataOcorrencia, LocalDateTime dataRegistro) {
        this.unidadeId = unidadeId;
        this.identificacaoUnidade = identificacaoUnidade;
        this.proprietarioId = proprietarioId;
        this.tipoInfracao = tipoInfracao;
        this.descricao = descricao;
        this.dataOcorrencia = dataOcorrencia;
        this.dataRegistro = dataRegistro;
        this.status = StatusNotificacao.PENDENTE;
    }

    /** Último instante em que a notificação ainda pode ser contestada. */
    public LocalDateTime prazoContestacao(int diasDePrazo) {
        return dataRegistro.plusDays(diasDePrazo);
    }

    public boolean prazoExpirado(LocalDateTime agora, int diasDePrazo) {
        return agora.isAfter(prazoContestacao(diasDePrazo));
    }

    public boolean pertenceA(Long usuarioId) {
        return proprietarioId.equals(usuarioId);
    }

    public boolean possuiContestacaoAberta() {
        return contestacao != null && contestacao.getStatus() == StatusContestacao.AGUARDANDO_ANALISE;
    }

    /** Liga a contestação recém-criada e muda o status (mesma transação). */
    public void registrarContestacao(Contestacao contestacao) {
        this.contestacao = contestacao;
        this.status = StatusNotificacao.CONTESTADA;
    }

    public void encerrar() {
        this.status = StatusNotificacao.ENCERRADA;
    }

    public Long getId() {
        return id;
    }

    public Long getUnidadeId() {
        return unidadeId;
    }

    public String getIdentificacaoUnidade() {
        return identificacaoUnidade;
    }

    public Long getProprietarioId() {
        return proprietarioId;
    }

    public TipoInfracao getTipoInfracao() {
        return tipoInfracao;
    }

    public String getDescricao() {
        return descricao;
    }

    public LocalDate getDataOcorrencia() {
        return dataOcorrencia;
    }

    public LocalDateTime getDataRegistro() {
        return dataRegistro;
    }

    public StatusNotificacao getStatus() {
        return status;
    }

    public Contestacao getContestacao() {
        return contestacao;
    }
}
