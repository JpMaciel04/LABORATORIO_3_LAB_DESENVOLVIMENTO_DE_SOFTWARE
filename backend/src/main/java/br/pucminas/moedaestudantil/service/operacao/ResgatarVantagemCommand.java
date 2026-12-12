package br.pucminas.moedaestudantil.service.operacao;

import br.pucminas.moedaestudantil.exception.TransicaoInvalidaException;
import br.pucminas.moedaestudantil.model.RegistroOperacao;
import br.pucminas.moedaestudantil.model.ResgateVantagem;
import br.pucminas.moedaestudantil.model.TipoOperacao;
import br.pucminas.moedaestudantil.model.Transacao;
import br.pucminas.moedaestudantil.service.ResgateService;

/**
 * Resgate de vantagem pelo aluno. Receiver: {@link ResgateService}. O estorno é o cancelamento do resgate,
 * cuja permissão é decidida pelo estado atual do resgate (padrão State - funcionalidade 2.3).
 */
class ResgatarVantagemCommand implements OperacaoCommand {

    private final ResgateService resgateService;
    private final RegistroOperacao registro;

    ResgatarVantagemCommand(ResgateService resgateService, RegistroOperacao registro) {
        this.resgateService = resgateService;
        this.registro = registro;
    }

    @Override
    public TipoOperacao getTipo() {
        return TipoOperacao.RESGATE_VANTAGEM;
    }

    @Override
    public Transacao executar() {
        return resgateService.resgatarVantagem(registro.getAluno().getId(), registro.getVantagem().getId());
    }

    @Override
    public void validarEstorno() {
        ResgateVantagem resgate = resgate();
        if (!resgate.permiteCancelamento()) {
            throw new TransicaoInvalidaException("Só é possível estornar um resgate cujo cupom ainda não foi utilizado. "
                    + "Situação atual: " + resgate.getSituacao().getDescricao().toLowerCase() + ".");
        }
    }

    @Override
    public Transacao compensar(String motivo) {
        return resgateService.cancelar(resgate(), motivo);
    }

    /** Recarrega pela id para obter a entidade concreta (e não um proxy da classe abstrata Transacao). */
    private ResgateVantagem resgate() {
        return resgateService.buscar(registro.getTransacao().getId());
    }
}
