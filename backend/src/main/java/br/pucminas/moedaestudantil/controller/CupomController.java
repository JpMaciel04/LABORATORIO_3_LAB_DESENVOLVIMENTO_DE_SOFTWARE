package br.pucminas.moedaestudantil.controller;

import br.pucminas.moedaestudantil.dto.ResgateDTO;
import br.pucminas.moedaestudantil.security.UsuarioAutenticado;
import br.pucminas.moedaestudantil.service.ResgateService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Conferência dos cupons pela empresa parceira (funcionalidade 2.3): lista e confirmação de utilização. */
@RestController
@RequestMapping("/api/cupons")
public class CupomController {

    private final ResgateService resgateService;

    public CupomController(ResgateService resgateService) {
        this.resgateService = resgateService;
    }

    @GetMapping
    public List<ResgateDTO> listar(@AuthenticationPrincipal UsuarioAutenticado empresa) {
        return resgateService.listarDaEmpresa(empresa.id()).stream().map(ResgateDTO::from).toList();
    }

    @PostMapping("/{codigo}/confirmacao")
    public ResgateDTO confirmar(@PathVariable String codigo, @AuthenticationPrincipal UsuarioAutenticado empresa) {
        return ResgateDTO.from(resgateService.confirmarUtilizacao(codigo, empresa.id()));
    }
}
