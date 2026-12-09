package br.ufpi.multaja.notificacoes.model;

public enum TipoInfracao {
    BARULHO("Barulho"),
    ANIMAIS("Animais"),
    LIXO("Lixo"),
    ESTACIONAMENTO("Estacionamento"),
    AREAS_COMUNS("Uso de áreas comuns"),
    OUTROS("Outros");

    private final String descricao;

    TipoInfracao(String descricao) {
        this.descricao = descricao;
    }

    public String getDescricao() {
        return descricao;
    }
}
