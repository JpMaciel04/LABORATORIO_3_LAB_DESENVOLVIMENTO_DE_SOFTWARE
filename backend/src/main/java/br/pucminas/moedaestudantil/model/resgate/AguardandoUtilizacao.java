package br.pucminas.moedaestudantil.model.resgate;

import br.pucminas.moedaestudantil.exception.TransicaoInvalidaException;
import br.pucminas.moedaestudantil.model.EmpresaParceira;
import br.pucminas.moedaestudantil.model.ResgateVantagem;

import java.time.LocalDateTime;

/** O cupom foi enviado ao aluno e pode ser usado até a data de validade. Único estado com três saídas. */
final class AguardandoUtilizacao extends EstadoResgateBase {

    @Override
    public void confirmar(ResgateVantagem resgate, EmpresaParceira empresa, LocalDateTime agora) {
        if (!resgate.getVantagem().getEmpresa().getId().equals(empresa.getId())) {
            throw new TransicaoInvalidaException("Este cupom pertence a outra empresa parceira.");
        }
        if (agora.isAfter(resgate.getValidoAte())) {
            throw new TransicaoInvalidaException("O cupom venceu e não pode mais ser utilizado.");
        }
        resgate.registrarUtilizacao(agora);
        resgate.mudarSituacao(SituacaoResgate.CONFIRMADO);
    }

    @Override
    public void cancelar(ResgateVantagem resgate, String motivo) {
        resgate.registrarCancelamento(motivo);
        resgate.mudarSituacao(SituacaoResgate.CANCELADO);
    }

    @Override
    public void expirar(ResgateVantagem resgate, LocalDateTime agora) {
        if (!agora.isAfter(resgate.getValidoAte())) {
            throw new TransicaoInvalidaException("O cupom ainda está dentro do prazo de validade.");
        }
        resgate.mudarSituacao(SituacaoResgate.EXPIRADO);
    }

    @Override
    public boolean permiteCancelamento() {
        return true;
    }

    @Override
    public SituacaoResgate situacao() {
        return SituacaoResgate.AGUARDANDO_UTILIZACAO;
    }
}
