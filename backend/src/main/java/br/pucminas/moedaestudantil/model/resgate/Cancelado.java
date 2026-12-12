package br.pucminas.moedaestudantil.model.resgate;

/** Estado final: O resgate foi cancelado e as moedas foram devolvidas ao aluno. Nenhum evento é aceito. */
final class Cancelado extends EstadoResgateBase {

    @Override
    public boolean isFinal() {
        return true;
    }

    @Override
    public SituacaoResgate situacao() {
        return SituacaoResgate.CANCELADO;
    }
}
