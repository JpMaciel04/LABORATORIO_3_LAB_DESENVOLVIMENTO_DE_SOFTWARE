package br.pucminas.moedaestudantil.service.operacao;

import br.pucminas.moedaestudantil.exception.RegraNegocioException;
import br.pucminas.moedaestudantil.model.Conta;
import br.pucminas.moedaestudantil.model.RegistroOperacao;
import br.pucminas.moedaestudantil.model.TipoOperacao;
import br.pucminas.moedaestudantil.model.Transacao;
import br.pucminas.moedaestudantil.service.EstornoService;
import br.pucminas.moedaestudantil.service.MoedaService;
import br.pucminas.moedaestudantil.service.NotificacaoService;
import br.pucminas.moedaestudantil.model.Estorno;

/** Envio de moedas do professor ao aluno. Receiver: {@link MoedaService}, que mantém as regras RN05 e RN06. */
class EnviarMoedasCommand implements OperacaoCommand {

    private final MoedaService moedaService;
    private final EstornoService estornoService;
    private final NotificacaoService notificacaoService;
    private final RegistroOperacao registro;

    EnviarMoedasCommand(MoedaService moedaService, EstornoService estornoService, NotificacaoService notificacaoService,
                        RegistroOperacao registro) {
        this.moedaService = moedaService;
        this.estornoService = estornoService;
        this.notificacaoService = notificacaoService;
        this.registro = registro;
    }

    @Override
    public TipoOperacao getTipo() {
        return TipoOperacao.ENVIO_MOEDAS;
    }

    @Override
    public Transacao executar() {
        return moedaService.enviarMoedas(registro.getSolicitante().getId(), registro.getAluno().getId(),
                registro.getValor(), registro.getMotivo());
    }

    /** As moedas só podem voltar ao professor se o aluno ainda as tiver. */
    @Override
    public void validarEstorno() {
        Conta contaAluno = registro.getTransacao().getContaDestino();
        int valor = registro.getTransacao().getValor();
        if (!contaAluno.possuiSaldo(valor)) {
            throw new RegraNegocioException("O aluno já utilizou parte destas moedas (saldo atual: "
                    + contaAluno.getSaldo() + ", necessário: " + valor + "). O estorno não pode ser realizado.");
        }
    }

    @Override
    public Transacao compensar(String motivo) {
        Estorno estorno = estornoService.compensar(registro.getTransacao(), motivo);
        notificacaoService.notificarEstorno(estorno, registro.getAluno());
        return estorno;
    }
}
