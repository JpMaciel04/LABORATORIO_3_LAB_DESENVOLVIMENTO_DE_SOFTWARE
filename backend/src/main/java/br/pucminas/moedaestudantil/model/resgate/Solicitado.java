package br.pucminas.moedaestudantil.model.resgate;

import br.pucminas.moedaestudantil.model.ResgateVantagem;

/** O aluno solicitou a vantagem e as moedas foram debitadas; falta emitir o cupom. */
final class Solicitado extends EstadoResgateBase {

    @Override
    public void cupomGerado(ResgateVantagem resgate, int validadeDias) {
        resgate.definirValidade(resgate.getDataHora().plusDays(validadeDias));
        resgate.mudarSituacao(SituacaoResgate.AGUARDANDO_UTILIZACAO);
    }

    /** Falha na emissão do cupom: o resgate é desfeito. */
    @Override
    public void cancelar(ResgateVantagem resgate, String motivo) {
        resgate.registrarCancelamento(motivo);
        resgate.mudarSituacao(SituacaoResgate.CANCELADO);
    }

    @Override
    public boolean permiteCancelamento() {
        return true;
    }

    @Override
    public SituacaoResgate situacao() {
        return SituacaoResgate.SOLICITADO;
    }
}
