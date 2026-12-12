package br.pucminas.moedaestudantil.service.operacao;

import br.pucminas.moedaestudantil.exception.RecursoNaoEncontradoException;
import br.pucminas.moedaestudantil.exception.RegraNegocioException;
import br.pucminas.moedaestudantil.model.Administrador;
import br.pucminas.moedaestudantil.model.Aluno;
import br.pucminas.moedaestudantil.model.Perfil;
import br.pucminas.moedaestudantil.model.Professor;
import br.pucminas.moedaestudantil.model.RegistroOperacao;
import br.pucminas.moedaestudantil.model.Vantagem;
import br.pucminas.moedaestudantil.repository.AdministradorRepository;
import br.pucminas.moedaestudantil.repository.AlunoRepository;
import br.pucminas.moedaestudantil.repository.ProfessorRepository;
import br.pucminas.moedaestudantil.repository.RegistroOperacaoRepository;
import br.pucminas.moedaestudantil.repository.VantagemRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Client do padrão Command (funcionalidade 2.6): traduz o pedido de cada usuário em um registro de operação e o
 * entrega ao {@link ExecutorOperacoes}. Também aplica as permissões de consulta, cancelamento e estorno.
 */
@Service
public class OperacaoService {

    private final ExecutorOperacoes executor;
    private final RegistroOperacaoRepository repository;
    private final ProfessorRepository professorRepository;
    private final AlunoRepository alunoRepository;
    private final VantagemRepository vantagemRepository;
    private final AdministradorRepository administradorRepository;

    public OperacaoService(ExecutorOperacoes executor, RegistroOperacaoRepository repository,
                           ProfessorRepository professorRepository, AlunoRepository alunoRepository,
                           VantagemRepository vantagemRepository, AdministradorRepository administradorRepository) {
        this.executor = executor;
        this.repository = repository;
        this.professorRepository = professorRepository;
        this.alunoRepository = alunoRepository;
        this.vantagemRepository = vantagemRepository;
        this.administradorRepository = administradorRepository;
    }

    /** Envio imediato ({@code agendadaPara} nulo) ou agendado para uma data futura. */
    public RegistroOperacao solicitarEnvio(Long professorId, Long alunoId, int valor, String motivo, LocalDateTime agendadaPara) {
        Professor professor = professorRepository.findByIdAndAtivoTrue(professorId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Professor " + professorId + " não encontrado."));
        Aluno aluno = alunoRepository.findByIdAndAtivoTrue(alunoId)
                .orElseThrow(() -> new RegraNegocioException("alunoId", "Selecione um aluno cadastrado."));
        if (agendadaPara != null) {
            if (!agendadaPara.isAfter(LocalDateTime.now())) {
                throw new RegraNegocioException("agendadaPara", "Escolha uma data e hora futuras.");
            }
            // Confere já no agendamento o que não muda até a efetivação; o saldo é conferido na data marcada.
            if (!professor.getInstituicao().getId().equals(aluno.getInstituicao().getId())) {
                throw new RegraNegocioException("alunoId", "Só é possível enviar moedas a alunos da sua instituição.");
            }
        }
        return executor.registrar(RegistroOperacao.envio(professor, aluno, valor, motivo, agendadaPara));
    }

    public RegistroOperacao solicitarResgate(Long alunoId, Long vantagemId) {
        Aluno aluno = alunoRepository.findByIdAndAtivoTrue(alunoId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Aluno " + alunoId + " não encontrado."));
        Vantagem vantagem = vantagemRepository.findByIdAndAtivaTrue(vantagemId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Vantagem " + vantagemId + " não está disponível."));
        return executor.registrar(RegistroOperacao.resgate(aluno, vantagem));
    }

    /** O administrador vê todas as operações; os demais, as que eles mesmos solicitaram. */
    @Transactional(readOnly = true)
    public List<RegistroOperacao> consultar(Long usuarioId, Perfil perfil) {
        return perfil == Perfil.ADMINISTRADOR
                ? repository.findAllByOrderByRegistradaEmDescIdDesc()
                : repository.findBySolicitanteIdOrderByRegistradaEmDescIdDesc(usuarioId);
    }

    /** Apenas operações pendentes; pelo próprio solicitante ou por um administrador. */
    public RegistroOperacao cancelar(Long registroId, Long usuarioId, Perfil perfil) {
        return executor.cancelar(registroId, registro -> {
            if (perfil != Perfil.ADMINISTRADOR && !registro.getSolicitante().getId().equals(usuarioId)) {
                throw new AccessDeniedException("A operação pertence a outro usuário.");
            }
        });
    }

    public RegistroOperacao estornar(Long registroId, String motivo, Long administradorId) {
        Administrador administrador = administradorRepository.findByIdAndAtivoTrue(administradorId)
                .orElseThrow(() -> new AccessDeniedException("Apenas administradores realizam estornos."));
        return executor.estornar(registroId, original -> RegistroOperacao.estorno(original, administrador, motivo));
    }
}
