package br.pucminas.moedaestudantil.model.resgate;

/** Estado final: O prazo do cupom terminou sem utilização; as moedas não são devolvidas. Nenhum evento é aceito. */
final class Expirado extends EstadoResgateBase {

    @Override
    public boolean isFinal() {
        return true;
    }

    @Override
    public SituacaoResgate situacao() {
        return SituacaoResgate.EXPIRADO;
    }
}
