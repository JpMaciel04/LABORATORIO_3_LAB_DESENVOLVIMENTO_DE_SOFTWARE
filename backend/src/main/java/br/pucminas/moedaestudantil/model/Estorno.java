package br.pucminas.moedaestudantil.model;

import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

/**
 * Operação compensatória (funcionalidade 2.6): movimenta as moedas no sentido inverso da transação original,
 * que é preservada e referenciada. Também registra a devolução das moedas de um resgate cancelado (2.3).
 */
@Entity
@DiscriminatorValue("ESTORNO")
public class Estorno extends Transacao {

    @ManyToOne
    @JoinColumn(name = "transacao_original_id")
    private Transacao transacaoOriginal;

    @Column(length = 500)
    private String motivo;

    protected Estorno() {
    }

    /** As contas são invertidas: quem recebeu na original devolve, quem pagou recebe de volta. */
    public Estorno(Transacao original, String motivo) {
        super(original.getValor(), original.getContaDestino(), original.getContaOrigem());
        this.transacaoOriginal = original;
        this.motivo = motivo;
    }

    @Override
    public String getDescricao() {
        return "Estorno de \"" + transacaoOriginal.getDescricao() + "\": " + motivo;
    }

    public Transacao getTransacaoOriginal() {
        return transacaoOriginal;
    }

    public String getMotivo() {
        return motivo;
    }
}
