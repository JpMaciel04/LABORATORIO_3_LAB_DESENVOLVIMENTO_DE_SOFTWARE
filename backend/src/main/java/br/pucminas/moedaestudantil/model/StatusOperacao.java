package br.pucminas.moedaestudantil.model;

/** Situação de uma operação registrada (diagrama de estados de RegistroOperacao - funcionalidade 2.6). */
public enum StatusOperacao {
    PENDENTE("Pendente"),
    EM_EXECUCAO("Em execução"),
    EFETIVADA("Efetivada"),
    FALHOU("Falhou"),
    CANCELADA("Cancelada"),
    ESTORNADA("Estornada");

    private final String descricao;

    StatusOperacao(String descricao) {
        this.descricao = descricao;
    }

    public String getDescricao() {
        return descricao;
    }
}
