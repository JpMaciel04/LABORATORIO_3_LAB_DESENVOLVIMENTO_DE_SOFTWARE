package br.pucminas.moedaestudantil.model;

import br.pucminas.moedaestudantil.model.resgate.EstadoResgate;
import br.pucminas.moedaestudantil.model.resgate.SituacaoResgate;
import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

import java.time.LocalDateTime;

/**
 * Troca de moedas do aluno por uma vantagem, identificada por um código de cupom único (RN10, RN11).
 * Release 3 (funcionalidade 2.3): é o Context do padrão State. As operações do ciclo de vida são delegadas ao
 * objeto de estado da situação atual, que valida a transição e define a próxima situação.
 */
@Entity
@DiscriminatorValue("RESGATE_VANTAGEM")
public class ResgateVantagem extends Transacao {

    @Column(name = "codigo_cupom", unique = true, length = 20)
    private String codigoCupom;

    @ManyToOne
    @JoinColumn(name = "vantagem_id")
    private Vantagem vantagem;

    @Enumerated(EnumType.STRING)
    @Column(length = 30)
    private SituacaoResgate situacao;

    @Column(name = "valido_ate")
    private LocalDateTime validoAte;

    @Column(name = "data_utilizacao")
    private LocalDateTime dataUtilizacao;

    @Column(name = "motivo_cancelamento", length = 500)
    private String motivoCancelamento;

    protected ResgateVantagem() {
    }

    public ResgateVantagem(Aluno aluno, Vantagem vantagem, String codigoCupom) {
        super(vantagem.getCustoMoedas(), aluno.getConta(), null);
        this.vantagem = vantagem;
        this.codigoCupom = codigoCupom;
        this.situacao = SituacaoResgate.SOLICITADO;
    }

    // ===== Eventos do ciclo de vida: delegados ao estado atual =====

    public void cupomGerado(int validadeDias) {
        estado().cupomGerado(this, validadeDias);
    }

    public void confirmar(EmpresaParceira empresa, LocalDateTime agora) {
        estado().confirmar(this, empresa, agora);
    }

    public void cancelar(String motivo) {
        estado().cancelar(this, motivo);
    }

    public void expirar(LocalDateTime agora) {
        estado().expirar(this, agora);
    }

    public boolean permiteCancelamento() {
        return estado().permiteCancelamento();
    }

    private EstadoResgate estado() {
        return situacao.estado();
    }

    // ===== Alterações feitas exclusivamente pelos objetos de estado (pacote model.resgate) =====

    public void mudarSituacao(SituacaoResgate nova) {
        this.situacao = nova;
    }

    public void definirValidade(LocalDateTime validoAte) {
        this.validoAte = validoAte;
    }

    public void registrarUtilizacao(LocalDateTime dataUtilizacao) {
        this.dataUtilizacao = dataUtilizacao;
    }

    public void registrarCancelamento(String motivo) {
        this.motivoCancelamento = motivo;
    }

    @Override
    public String getDescricao() {
        return "Resgate: " + vantagem.getNome();
    }

    public String getCodigoCupom() {
        return codigoCupom;
    }

    public Vantagem getVantagem() {
        return vantagem;
    }

    public SituacaoResgate getSituacao() {
        return situacao;
    }

    public LocalDateTime getValidoAte() {
        return validoAte;
    }

    public LocalDateTime getDataUtilizacao() {
        return dataUtilizacao;
    }

    public String getMotivoCancelamento() {
        return motivoCancelamento;
    }
}
