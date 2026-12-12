package br.pucminas.moedaestudantil.service.operacao;

import br.pucminas.moedaestudantil.model.RegistroOperacao;
import br.pucminas.moedaestudantil.service.EstornoService;
import br.pucminas.moedaestudantil.service.MoedaService;
import br.pucminas.moedaestudantil.service.NotificacaoService;
import br.pucminas.moedaestudantil.service.ResgateService;
import org.springframework.stereotype.Component;

/**
 * Reconstrói o comando a partir do registro persistido, ligando-o aos seus receivers. Assim uma operação agendada
 * pode ser executada depois, por outro solicitante (o agendador), e uma operação antiga pode ser estornada.
 */
@Component
class FabricaComandos {

    private final MoedaService moedaService;
    private final ResgateService resgateService;
    private final EstornoService estornoService;
    private final NotificacaoService notificacaoService;

    FabricaComandos(MoedaService moedaService, ResgateService resgateService, EstornoService estornoService,
                    NotificacaoService notificacaoService) {
        this.notificacaoService = notificacaoService;
        this.moedaService = moedaService;
        this.resgateService = resgateService;
        this.estornoService = estornoService;
    }

    OperacaoCommand criar(RegistroOperacao registro) {
        return switch (registro.getTipo()) {
            case ENVIO_MOEDAS -> new EnviarMoedasCommand(moedaService, estornoService, notificacaoService, registro);
            case RESGATE_VANTAGEM -> new ResgatarVantagemCommand(resgateService, registro);
            case ESTORNO -> new EstornoCommand(criar(registro.getOperacaoOriginal()), registro.getMotivo());
        };
    }
}
