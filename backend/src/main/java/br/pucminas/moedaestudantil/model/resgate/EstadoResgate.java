package br.pucminas.moedaestudantil.model.resgate;

import br.pucminas.moedaestudantil.model.EmpresaParceira;
import br.pucminas.moedaestudantil.model.ResgateVantagem;

import java.time.LocalDateTime;

/**
 * Padrão State (funcionalidade 2.3): cada situação do resgate é uma classe que decide quais eventos aceita e
 * para qual situação o resgate passa. O ResgateVantagem (Context) apenas delega a operação ao estado atual.
 */
public interface EstadoResgate {

    /** O código do cupom foi gerado: o cupom passa a valer por {@code validadeDias} dias. */
    void cupomGerado(ResgateVantagem resgate, int validadeDias);

    /** A empresa parceira confirmou a utilização do cupom na troca presencial. */
    void confirmar(ResgateVantagem resgate, EmpresaParceira empresa, LocalDateTime agora);

    /** Cancelamento pelo aluno ou por estorno administrativo. As moedas são devolvidas pelo serviço. */
    void cancelar(ResgateVantagem resgate, String motivo);

    /** O prazo de utilização terminou sem que o cupom fosse usado. */
    void expirar(ResgateVantagem resgate, LocalDateTime agora);

    SituacaoResgate situacao();

    /** Estados finais não aceitam nenhum evento. */
    default boolean isFinal() {
        return false;
    }

    default boolean permiteCancelamento() {
        return false;
    }
}
