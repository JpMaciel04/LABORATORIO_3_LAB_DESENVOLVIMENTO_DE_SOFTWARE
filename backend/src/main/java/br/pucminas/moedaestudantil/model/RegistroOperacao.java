package br.pucminas.moedaestudantil.model;

import br.pucminas.moedaestudantil.exception.TransicaoInvalidaException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.LocalDateTime;

/**
 * Registro persistido de um comando (funcionalidade 2.6): quem pediu, o quê, quando e com qual resultado.
 * Guarda os parâmetros necessários para reconstruir o comando e nunca é apagado: o estorno gera um novo registro
 * ligado ao original.
 */
@Entity
@Table(name = "registro_operacao")
public class RegistroOperacao {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private TipoOperacao tipo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatusOperacao status = StatusOperacao.PENDENTE;

    @ManyToOne(optional = false)
    @JoinColumn(name = "solicitante_id", nullable = false)
    private Usuario solicitante;

    // ----- Parâmetros do comando -----

    @ManyToOne
    @JoinColumn(name = "aluno_id")
    private Aluno aluno;

    @ManyToOne
    @JoinColumn(name = "vantagem_id")
    private Vantagem vantagem;

    private Integer valor;

    @Column(length = 500)
    private String motivo;

    // ----- Ciclo de vida -----

    @Column(name = "registrada_em", nullable = false)
    private LocalDateTime registradaEm;

    @Column(name = "agendada_para")
    private LocalDateTime agendadaPara;

    @Column(name = "efetivada_em")
    private LocalDateTime efetivadaEm;

    @Column(name = "cancelada_em")
    private LocalDateTime canceladaEm;

    @Column(name = "motivo_falha", length = 500)
    private String motivoFalha;

    @ManyToOne
    @JoinColumn(name = "transacao_id")
    private Transacao transacao;

    @ManyToOne
    @JoinColumn(name = "operacao_original_id")
    private RegistroOperacao operacaoOriginal;

    @ManyToOne
    @JoinColumn(name = "estornada_por_id")
    private RegistroOperacao estornadaPor;

    /** Bloqueio otimista: impede que o agendador efetive uma operação que o usuário acabou de cancelar. */
    @Version
    @Column(nullable = false)
    private long versao;

    protected RegistroOperacao() {
    }

    private RegistroOperacao(TipoOperacao tipo, Usuario solicitante) {
        this.tipo = tipo;
        this.solicitante = solicitante;
        this.registradaEm = LocalDateTime.now();
    }

    /** Envio de moedas, imediato ({@code agendadaPara} nulo) ou agendado. */
    public static RegistroOperacao envio(Professor professor, Aluno aluno, int valor, String motivo, LocalDateTime agendadaPara) {
        RegistroOperacao registro = new RegistroOperacao(TipoOperacao.ENVIO_MOEDAS, professor);
        registro.aluno = aluno;
        registro.valor = valor;
        registro.motivo = motivo;
        registro.agendadaPara = agendadaPara;
        return registro;
    }

    public static RegistroOperacao resgate(Aluno aluno, Vantagem vantagem) {
        RegistroOperacao registro = new RegistroOperacao(TipoOperacao.RESGATE_VANTAGEM, aluno);
        registro.aluno = aluno;
        registro.vantagem = vantagem;
        registro.valor = vantagem.getCustoMoedas();
        return registro;
    }

    public static RegistroOperacao estorno(RegistroOperacao original, Administrador administrador, String motivo) {
        RegistroOperacao registro = new RegistroOperacao(TipoOperacao.ESTORNO, administrador);
        registro.operacaoOriginal = original;
        registro.valor = original.valor;
        registro.motivo = motivo;
        return registro;
    }

    // ===== Transições (diagrama de estados de RegistroOperacao) =====

    /** Uma operação agendada só é efetivada quando a data chega. */
    public boolean aguardaAgendamento(LocalDateTime agora) {
        return status == StatusOperacao.PENDENTE && agendadaPara != null && agendadaPara.isAfter(agora);
    }

    public void iniciar() {
        exigir(StatusOperacao.PENDENTE, "efetivar");
        status = StatusOperacao.EM_EXECUCAO;
    }

    /** Sucesso: guarda a transação gerada. Se for um estorno, a operação original passa a Estornada. */
    public void efetivar(Transacao transacaoGerada) {
        exigir(StatusOperacao.EM_EXECUCAO, "concluir");
        this.transacao = transacaoGerada;
        this.efetivadaEm = LocalDateTime.now();
        this.status = StatusOperacao.EFETIVADA;
        if (operacaoOriginal != null) {
            operacaoOriginal.marcarEstornada(this);
        }
    }

    public void falhar(String motivoFalha) {
        this.motivoFalha = motivoFalha == null ? "Erro inesperado." : motivoFalha.substring(0, Math.min(500, motivoFalha.length()));
        this.status = StatusOperacao.FALHOU;
    }

    public void cancelar() {
        if (status == StatusOperacao.EFETIVADA) {
            throw new TransicaoInvalidaException("A operação já foi efetivada: não pode ser cancelada, apenas estornada.");
        }
        exigir(StatusOperacao.PENDENTE, "cancelar");
        this.canceladaEm = LocalDateTime.now();
        this.status = StatusOperacao.CANCELADA;
    }

    /** Pré-condições comuns a todo estorno; as regras específicas de cada tipo ficam no comando. */
    public void verificarEstornavel() {
        if (tipo == TipoOperacao.ESTORNO) {
            throw new TransicaoInvalidaException("Um estorno não pode ser estornado.");
        }
        exigir(StatusOperacao.EFETIVADA, "estornar");
    }

    private void marcarEstornada(RegistroOperacao estorno) {
        exigir(StatusOperacao.EFETIVADA, "estornar");
        this.estornadaPor = estorno;
        this.status = StatusOperacao.ESTORNADA;
    }

    private void exigir(StatusOperacao esperado, String acao) {
        if (status != esperado) {
            throw new TransicaoInvalidaException("Não é possível " + acao + " uma operação com status "
                    + status.getDescricao().toLowerCase() + ".");
        }
    }

    public Long getId() {
        return id;
    }

    public TipoOperacao getTipo() {
        return tipo;
    }

    public StatusOperacao getStatus() {
        return status;
    }

    public Usuario getSolicitante() {
        return solicitante;
    }

    public Aluno getAluno() {
        return aluno;
    }

    public Vantagem getVantagem() {
        return vantagem;
    }

    public Integer getValor() {
        return valor;
    }

    public String getMotivo() {
        return motivo;
    }

    public LocalDateTime getRegistradaEm() {
        return registradaEm;
    }

    public LocalDateTime getAgendadaPara() {
        return agendadaPara;
    }

    public LocalDateTime getEfetivadaEm() {
        return efetivadaEm;
    }

    public LocalDateTime getCanceladaEm() {
        return canceladaEm;
    }

    public String getMotivoFalha() {
        return motivoFalha;
    }

    public Transacao getTransacao() {
        return transacao;
    }

    public RegistroOperacao getOperacaoOriginal() {
        return operacaoOriginal;
    }

    public RegistroOperacao getEstornadaPor() {
        return estornadaPor;
    }
}
