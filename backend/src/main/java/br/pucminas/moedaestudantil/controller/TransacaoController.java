package br.pucminas.moedaestudantil.controller;

import br.pucminas.moedaestudantil.dto.EnvioMoedasDTO;
import br.pucminas.moedaestudantil.dto.ExtratoDTO;
import br.pucminas.moedaestudantil.dto.ResgateDTO;
import br.pucminas.moedaestudantil.dto.TransacaoDTO;
import br.pucminas.moedaestudantil.security.UsuarioAutenticado;
import br.pucminas.moedaestudantil.service.ExtratoService;
import br.pucminas.moedaestudantil.service.ResgateService;
import br.pucminas.moedaestudantil.service.operacao.OperacaoService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Movimentações de moedas: quem as realiza é sempre o usuário autenticado, nunca um id informado na requisição.
 * Release 3: envios e resgates passam pelo histórico de operações (Command) e os resgates têm ciclo de vida (State).
 */
@RestController
@RequestMapping("/api/transacoes")
public class TransacaoController {

    private final OperacaoService operacaoService;
    private final ResgateService resgateService;
    private final ExtratoService extratoService;

    public TransacaoController(OperacaoService operacaoService, ResgateService resgateService, ExtratoService extratoService) {
        this.operacaoService = operacaoService;
        this.resgateService = resgateService;
        this.extratoService = extratoService;
    }

    @PostMapping("/envios")
    @ResponseStatus(HttpStatus.CREATED)
    public TransacaoDTO enviarMoedas(@RequestBody @Valid EnvioMoedasDTO dto,
                                     @AuthenticationPrincipal UsuarioAutenticado professor) {
        return TransacaoDTO.from(operacaoService
                .solicitarEnvio(professor.id(), dto.alunoId(), dto.valor(), dto.motivo(), null).getTransacao());
    }

    @PostMapping("/resgates/{vantagemId}")
    @ResponseStatus(HttpStatus.CREATED)
    public TransacaoDTO resgatarVantagem(@PathVariable Long vantagemId,
                                         @AuthenticationPrincipal UsuarioAutenticado aluno) {
        return TransacaoDTO.from(operacaoService.solicitarResgate(aluno.id(), vantagemId).getTransacao());
    }

    /** Resgates do aluno logado, com a situação de cada cupom (funcionalidade 2.3). */
    @GetMapping("/resgates")
    public List<ResgateDTO> listarResgates(@AuthenticationPrincipal UsuarioAutenticado aluno) {
        return resgateService.listarDoAluno(aluno.id()).stream().map(ResgateDTO::from).toList();
    }

    /** O aluno desiste de um cupom ainda não utilizado: as moedas voltam ao saldo. */
    @PostMapping("/resgates/{resgateId}/cancelamento")
    public TransacaoDTO cancelarResgate(@PathVariable Long resgateId,
                                        @AuthenticationPrincipal UsuarioAutenticado aluno) {
        return TransacaoDTO.from(resgateService.cancelarPeloAluno(resgateId, aluno.id()));
    }

    @GetMapping("/extrato")
    public ExtratoDTO consultarExtrato(@AuthenticationPrincipal UsuarioAutenticado usuario) {
        return ExtratoDTO.from(extratoService.consultarExtrato(usuario.id()));
    }
}
