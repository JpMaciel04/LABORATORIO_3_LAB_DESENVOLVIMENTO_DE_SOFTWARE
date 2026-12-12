package br.pucminas.moedaestudantil.service.operacao;

import br.pucminas.moedaestudantil.exception.TransicaoInvalidaException;
import br.pucminas.moedaestudantil.model.TipoOperacao;
import br.pucminas.moedaestudantil.model.Transacao;

/**
 * Estorno administrativo: executa a compensação do comando original. A regra é conferida de novo na execução,
 * dentro da mesma transação que movimenta as moedas, porque o saldo pode ter mudado desde a solicitação.
 */
class EstornoCommand implements OperacaoCommand {

    private final OperacaoCommand original;
    private final String motivo;

    EstornoCommand(OperacaoCommand original, String motivo) {
        this.original = original;
        this.motivo = motivo;
    }

    @Override
    public TipoOperacao getTipo() {
        return TipoOperacao.ESTORNO;
    }

    @Override
    public Transacao executar() {
        original.validarEstorno();
        return original.compensar(motivo);
    }

    @Override
    public void validarEstorno() {
        throw new TransicaoInvalidaException("Um estorno não pode ser estornado.");
    }

    @Override
    public Transacao compensar(String motivo) {
        throw new TransicaoInvalidaException("Um estorno não pode ser estornado.");
    }
}
