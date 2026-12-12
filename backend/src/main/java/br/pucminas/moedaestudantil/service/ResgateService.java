package br.pucminas.moedaestudantil.service;

import br.pucminas.moedaestudantil.exception.RecursoNaoEncontradoException;
import br.pucminas.moedaestudantil.model.Aluno;
import br.pucminas.moedaestudantil.model.EmpresaParceira;
import br.pucminas.moedaestudantil.model.Estorno;
import br.pucminas.moedaestudantil.model.ResgateVantagem;
import br.pucminas.moedaestudantil.model.Vantagem;
import br.pucminas.moedaestudantil.model.resgate.SituacaoResgate;
import br.pucminas.moedaestudantil.repository.AlunoRepository;
import br.pucminas.moedaestudantil.repository.EmpresaParceiraRepository;
import br.pucminas.moedaestudantil.repository.ResgateComAluno;
import br.pucminas.moedaestudantil.repository.ResgateVantagemRepository;
import br.pucminas.moedaestudantil.repository.TransacaoRepository;
import br.pucminas.moedaestudantil.repository.VantagemRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

/**
 * Troca de moedas por uma vantagem (UC09, UC12; RN10, RN11) e, na Release 3, o ciclo de vida do resgate
 * (funcionalidade 2.3). O serviço coordena o caso de uso; quem decide se cada transição é permitida é o
 * objeto de estado do resgate (padrão State).
 */
@Service
public class ResgateService {

    /** Sem os caracteres que se confundem na conferência presencial: 0/O e 1/I. */
    private static final String ALFABETO_CUPOM = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int GRUPOS_CUPOM = 3;
    private static final int CARACTERES_POR_GRUPO = 4;
    public static final String MOTIVO_CANCELAMENTO_ALUNO = "Cancelado pelo aluno.";

    private final AlunoRepository alunoRepository;
    private final VantagemRepository vantagemRepository;
    private final TransacaoRepository transacaoRepository;
    private final ResgateVantagemRepository resgateRepository;
    private final EmpresaParceiraRepository empresaRepository;
    private final EstornoService estornoService;
    private final NotificacaoService notificacaoService;
    private final int validadeCupomDias;
    private final SecureRandom aleatorio = new SecureRandom();

    public ResgateService(AlunoRepository alunoRepository, VantagemRepository vantagemRepository,
                          TransacaoRepository transacaoRepository, ResgateVantagemRepository resgateRepository,
                          EmpresaParceiraRepository empresaRepository, EstornoService estornoService,
                          NotificacaoService notificacaoService,
                          @Value("${app.resgates.validade-dias}") int validadeCupomDias) {
        this.alunoRepository = alunoRepository;
        this.vantagemRepository = vantagemRepository;
        this.transacaoRepository = transacaoRepository;
        this.resgateRepository = resgateRepository;
        this.empresaRepository = empresaRepository;
        this.estornoService = estornoService;
        this.notificacaoService = notificacaoService;
        this.validadeCupomDias = validadeCupomDias;
    }

    /** Solicitado → (cupom gerado) → Aguardando utilização. */
    @Transactional
    public ResgateVantagem resgatarVantagem(Long alunoId, Long vantagemId) {
        Aluno aluno = alunoRepository.findByIdAndAtivoTrue(alunoId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Aluno " + alunoId + " não encontrado."));
        Vantagem vantagem = vantagemRepository.findByIdAndAtivaTrue(vantagemId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Vantagem " + vantagemId + " não está disponível."));

        aluno.getConta().debitar(vantagem.getCustoMoedas());
        ResgateVantagem resgate = new ResgateVantagem(aluno, vantagem, gerarCodigoCupom());
        resgate.cupomGerado(validadeCupomDias);
        resgate = transacaoRepository.save(resgate);

        notificacaoService.enviarCupomAluno(resgate, aluno);
        notificacaoService.notificarEmpresaParceira(resgate, aluno);
        return resgate;
    }

    /** A empresa informa o código apresentado pelo aluno: Aguardando utilização → Confirmado. */
    @Transactional
    public ResgateVantagem confirmarUtilizacao(String codigoCupom, Long empresaId) {
        EmpresaParceira empresa = empresaRepository.findByIdAndAtivoTrue(empresaId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Empresa " + empresaId + " não encontrada."));
        String codigo = codigoCupom == null ? "" : codigoCupom.trim().toUpperCase(Locale.ROOT);
        // Cupons de outras empresas se comportam como inexistentes: a empresa não descobre códigos alheios.
        ResgateVantagem resgate = resgateRepository.findByCodigoCupom(codigo)
                .filter(r -> r.getVantagem().getEmpresa().getId().equals(empresaId))
                .orElseThrow(() -> new RecursoNaoEncontradoException("Cupom " + codigo + " não encontrado."));

        resgate.confirmar(empresa, LocalDateTime.now());
        avisarAluno(resgate);
        return resgate;
    }

    /** Cancelamento pedido pelo aluno, apenas para os próprios resgates. */
    @Transactional
    public Estorno cancelarPeloAluno(Long resgateId, Long alunoId) {
        ResgateVantagem resgate = resgateRepository.findByAluno(alunoId).stream()
                .filter(r -> r.getId().equals(resgateId))
                .findFirst()
                .orElseThrow(() -> new RecursoNaoEncontradoException("Resgate " + resgateId + " não encontrado."));
        return cancelar(resgate, MOTIVO_CANCELAMENTO_ALUNO);
    }

    /**
     * Cancela o resgate (o estado decide se é permitido) e devolve as moedas por meio de uma transação de estorno.
     * Usado pelo aluno e pelo estorno administrativo (funcionalidade 2.6).
     */
    @Transactional
    public Estorno cancelar(ResgateVantagem resgate, String motivo) {
        resgate.cancelar(motivo);
        Estorno estorno = estornoService.compensar(resgate, motivo);
        avisarAluno(resgate);
        return estorno;
    }

    /** Aguardando utilização → Expirado, para os cupons vencidos. As moedas não são devolvidas. */
    @Transactional
    public int expirarVencidos(LocalDateTime agora) {
        List<ResgateVantagem> vencidos = resgateRepository.findBySituacaoAndValidoAteBefore(SituacaoResgate.AGUARDANDO_UTILIZACAO, agora);
        for (ResgateVantagem resgate : vencidos) {
            resgate.expirar(agora);
            avisarAluno(resgate);
        }
        return vencidos.size();
    }

    @Transactional(readOnly = true)
    public ResgateVantagem buscar(Long resgateId) {
        return resgateRepository.findById(resgateId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Resgate " + resgateId + " não encontrado."));
    }

    @Transactional(readOnly = true)
    public List<ResgateVantagem> listarDoAluno(Long alunoId) {
        return resgateRepository.findByAluno(alunoId);
    }

    @Transactional(readOnly = true)
    public List<ResgateComAluno> listarDaEmpresa(Long empresaId) {
        return resgateRepository.findByEmpresa(empresaId);
    }

    private void avisarAluno(ResgateVantagem resgate) {
        alunoRepository.findByConta(resgate.getContaOrigem())
                .ifPresent(aluno -> notificacaoService.notificarSituacaoResgate(resgate, aluno));
    }

    /** Código no formato XXXX-XXXX-XXXX. A coluna codigo_cupom é UNIQUE: o banco garante a unicidade (RN11). */
    private String gerarCodigoCupom() {
        StringBuilder codigo = new StringBuilder();
        for (int grupo = 0; grupo < GRUPOS_CUPOM; grupo++) {
            if (grupo > 0) {
                codigo.append('-');
            }
            for (int i = 0; i < CARACTERES_POR_GRUPO; i++) {
                codigo.append(ALFABETO_CUPOM.charAt(aleatorio.nextInt(ALFABETO_CUPOM.length())));
            }
        }
        return codigo.toString();
    }
}
