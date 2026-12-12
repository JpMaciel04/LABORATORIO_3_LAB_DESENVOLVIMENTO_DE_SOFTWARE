package br.pucminas.moedaestudantil.exception;

/**
 * Operação não permitida no estado atual de um objeto com ciclo de vida (resgate ou operação registrada).
 * É uma regra de negócio violada, por isso responde HTTP 422 pelo GlobalExceptionHandler.
 */
public class TransicaoInvalidaException extends RegraNegocioException {

    public TransicaoInvalidaException(String mensagem) {
        super(mensagem);
    }
}
