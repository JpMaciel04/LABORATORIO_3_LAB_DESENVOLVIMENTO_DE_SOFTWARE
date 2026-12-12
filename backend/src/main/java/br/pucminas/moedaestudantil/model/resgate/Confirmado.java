package br.pucminas.moedaestudantil.model.resgate;

/** Estado final: A empresa parceira confirmou a utilização do cupom. Nenhum evento é aceito. */
final class Confirmado extends EstadoResgateBase {

    @Override
    public boolean isFinal() {
        return true;
    }

    @Override
    public SituacaoResgate situacao() {
        return SituacaoResgate.CONFIRMADO;
    }
}
