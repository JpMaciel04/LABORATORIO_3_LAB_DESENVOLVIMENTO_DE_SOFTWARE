package br.pucminas.moedaestudantil.controller;

import br.pucminas.moedaestudantil.dto.AgendamentoEnvioDTO;
import br.pucminas.moedaestudantil.dto.EstornoDTO;
import br.pucminas.moedaestudantil.dto.OperacaoDTO;
import br.pucminas.moedaestudantil.security.UsuarioAutenticado;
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

/** Histórico, agendamento, cancelamento e estorno de operações (funcionalidade 2.6). */
@RestController
@RequestMapping("/api/operacoes")
public class OperacaoController {

    private final OperacaoService operacaoService;

    public OperacaoController(OperacaoService operacaoService) {
        this.operacaoService = operacaoService;
    }

    @GetMapping
    public List<OperacaoDTO> consultar(@AuthenticationPrincipal UsuarioAutenticado usuario) {
        return operacaoService.consultar(usuario.id(), usuario.perfil()).stream().map(OperacaoDTO::from).toList();
    }

    @PostMapping("/envios")
    @ResponseStatus(HttpStatus.CREATED)
    public OperacaoDTO agendarEnvio(@RequestBody @Valid AgendamentoEnvioDTO dto,
                                    @AuthenticationPrincipal UsuarioAutenticado professor) {
        return OperacaoDTO.from(operacaoService.solicitarEnvio(professor.id(), dto.alunoId(), dto.valor(), dto.motivo(),
                dto.agendadaPara()));
    }

    @PostMapping("/{id}/cancelamento")
    public OperacaoDTO cancelar(@PathVariable Long id, @AuthenticationPrincipal UsuarioAutenticado usuario) {
        return OperacaoDTO.from(operacaoService.cancelar(id, usuario.id(), usuario.perfil()));
    }

    /** Responde com a operação de estorno criada, que referencia a original. */
    @PostMapping("/{id}/estorno")
    @ResponseStatus(HttpStatus.CREATED)
    public OperacaoDTO estornar(@PathVariable Long id, @RequestBody @Valid EstornoDTO dto,
                                @AuthenticationPrincipal UsuarioAutenticado administrador) {
        return OperacaoDTO.from(operacaoService.estornar(id, dto.motivo(), administrador.id()));
    }
}
