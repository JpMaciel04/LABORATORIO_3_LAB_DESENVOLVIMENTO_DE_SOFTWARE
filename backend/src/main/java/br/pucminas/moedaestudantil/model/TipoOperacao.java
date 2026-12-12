package br.pucminas.moedaestudantil.model;

/** Tipos de comando que o ExecutorOperacoes sabe registrar e executar (funcionalidade 2.6). */
public enum TipoOperacao {
    ENVIO_MOEDAS("Envio de moedas"),
    RESGATE_VANTAGEM("Resgate de vantagem"),
    ESTORNO("Estorno");

    private final String descricao;

    TipoOperacao(String descricao) {
        this.descricao = descricao;
    }

    public String getDescricao() {
        return descricao;
    }
}
