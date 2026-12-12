package br.pucminas.moedaestudantil.service.operacao;

import br.pucminas.moedaestudantil.model.TipoOperacao;
import br.pucminas.moedaestudantil.model.Transacao;

/**
 * Padrão Command (funcionalidade 2.6): uma operação de negócio encapsulada em um objeto, que o
 * {@link ExecutorOperacoes} registra, executa, cancela e estorna sem conhecer o tipo concreto.
 */
public interface OperacaoCommand {

    TipoOperacao getTipo();

    /** Efetiva a operação nos receivers (services e contas) e devolve a transação gerada. */
    Transacao executar();

    /** Regra de estorno específica do tipo: lança RegraNegocioException com o motivo quando não é permitido. */
    void validarEstorno();

    /** Gera a operação compensatória da transação efetivada por este comando. */
    Transacao compensar(String motivo);
}
