package br.pucminas.moedaestudantil.model.resgate;

/**
 * Valor persistido da situação do resgate (coluna transacao.situacao). Cada constante aponta para o objeto de
 * estado que contém o comportamento: o JPA grava um texto simples e as regras ficam nas classes de estado.
 */
public enum SituacaoResgate {

    SOLICITADO("Solicitado", new Solicitado()),
    AGUARDANDO_UTILIZACAO("Aguardando utilização", new AguardandoUtilizacao()),
    CONFIRMADO("Confirmado", new Confirmado()),
    CANCELADO("Cancelado", new Cancelado()),
    EXPIRADO("Expirado", new Expirado());

    private final String descricao;
    private final EstadoResgate estado;

    SituacaoResgate(String descricao, EstadoResgate estado) {
        this.descricao = descricao;
        this.estado = estado;
    }

    public EstadoResgate estado() {
        return estado;
    }

    public String getDescricao() {
        return descricao;
    }
}
