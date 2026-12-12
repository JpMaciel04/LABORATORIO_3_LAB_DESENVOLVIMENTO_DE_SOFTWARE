package br.pucminas.moedaestudantil.model.resgate;

import br.pucminas.moedaestudantil.exception.TransicaoInvalidaException;
import br.pucminas.moedaestudantil.model.EmpresaParceira;
import br.pucminas.moedaestudantil.model.ResgateVantagem;

import java.time.LocalDateTime;

/**
 * Recusa todos os eventos por padrão: cada estado concreto sobrescreve apenas as transições que permite.
 * Assim, uma transição não prevista (ex.: Confirmado → Solicitado) é impossível por construção.
 */
abstract class EstadoResgateBase implements EstadoResgate {

    @Override
    public void cupomGerado(ResgateVantagem resgate, int validadeDias) {
        throw recusar("gerar o cupom de");
    }

    @Override
    public void confirmar(ResgateVantagem resgate, EmpresaParceira empresa, LocalDateTime agora) {
        throw recusar("confirmar a utilização de");
    }

    @Override
    public void cancelar(ResgateVantagem resgate, String motivo) {
        throw recusar("cancelar");
    }

    @Override
    public void expirar(ResgateVantagem resgate, LocalDateTime agora) {
        throw recusar("expirar");
    }

    private TransicaoInvalidaException recusar(String acao) {
        return new TransicaoInvalidaException("Não é possível " + acao + " um resgate "
                + situacao().getDescricao().toLowerCase() + ".");
    }
}
