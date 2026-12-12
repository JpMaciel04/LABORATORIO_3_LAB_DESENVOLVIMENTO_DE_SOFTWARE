package br.pucminas.moedaestudantil.service;

import br.pucminas.moedaestudantil.DadosDeTeste;
import br.pucminas.moedaestudantil.exception.RegraNegocioException;
import br.pucminas.moedaestudantil.model.Administrador;
import br.pucminas.moedaestudantil.model.Aluno;
import br.pucminas.moedaestudantil.model.Professor;
import br.pucminas.moedaestudantil.model.RegistroOperacao;
import br.pucminas.moedaestudantil.model.StatusOperacao;
import br.pucminas.moedaestudantil.repository.AdministradorRepository;
import br.pucminas.moedaestudantil.repository.AlunoRepository;
import br.pucminas.moedaestudantil.repository.ProfessorRepository;
import br.pucminas.moedaestudantil.repository.RegistroOperacaoRepository;
import br.pucminas.moedaestudantil.service.operacao.OperacaoService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * O executor de operações (padrão Command) usa uma transação por etapa: quando o comando falha, as movimentações
 * são desfeitas, mas o registro da falha é confirmado no histórico. Sem @Transactional no teste, porque as
 * transações precisam ser confirmadas de verdade; por isso o teste usa um banco próprio.
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:teste_executor;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1")
@ActiveProfiles({"h2", "teste"})
class ExecutorOperacoesTransacaoTest {

    @Autowired
    private OperacaoService operacaoService;
    @Autowired
    private MoedaService moedaService;
    @Autowired
    private ProfessorRepository professorRepository;
    @Autowired
    private AlunoRepository alunoRepository;
    @Autowired
    private AdministradorRepository administradorRepository;
    @Autowired
    private RegistroOperacaoRepository registroRepository;

    @Test
    void falhaEConfirmadaNoHistoricoEnquantoAsMoedasVoltamAoEstadoAnterior() {
        moedaService.creditarMoedasSemestrais("2032-1");
        Professor professor = professorRepository.findAll().getFirst();
        Aluno aluno = alunoRepository.save(DadosDeTeste.aluno("executor@email.com", "22222222222", professor.getInstituicao()));
        int saldoProfessor = saldoDe(professor);

        assertThatThrownBy(() -> operacaoService.solicitarEnvio(professor.getId(), aluno.getId(), saldoProfessor + 1, "Motivo", null))
                .isInstanceOf(RegraNegocioException.class);

        RegistroOperacao falha = registroRepository.findBySolicitanteIdOrderByRegistradaEmDescIdDesc(professor.getId()).getFirst();
        assertThat(falha.getStatus()).isEqualTo(StatusOperacao.FALHOU);
        assertThat(falha.getMotivoFalha()).contains("Saldo insuficiente");
        assertThat(saldoDe(professor)).isEqualTo(saldoProfessor);
        assertThat(alunoRepository.findById(aluno.getId()).orElseThrow().getConta().getSaldo()).isZero();
    }

    @Test
    void estornoConfirmadoMarcaAOriginalComoEstornadaEReverteOsSaldos() {
        moedaService.creditarMoedasSemestrais("2032-2");
        Professor professor = professorRepository.findAll().getFirst();
        Aluno aluno = alunoRepository.save(DadosDeTeste.aluno("estorno@email.com", "33333333333", professor.getInstituicao()));
        Administrador administrador = administradorRepository.findAll().getFirst();
        int saldoProfessor = saldoDe(professor);

        RegistroOperacao envio = operacaoService.solicitarEnvio(professor.getId(), aluno.getId(), 25, "Participação", null);
        RegistroOperacao estorno = operacaoService.estornar(envio.getId(), "Engano", administrador.getId());

        assertThat(estorno.getStatus()).isEqualTo(StatusOperacao.EFETIVADA);
        assertThat(registroRepository.findById(envio.getId()).orElseThrow().getStatus()).isEqualTo(StatusOperacao.ESTORNADA);
        assertThat(saldoDe(professor)).isEqualTo(saldoProfessor);
        assertThat(alunoRepository.findById(aluno.getId()).orElseThrow().getConta().getSaldo()).isZero();
    }

    private int saldoDe(Professor professor) {
        return professorRepository.findById(professor.getId()).orElseThrow().getConta().getSaldo();
    }
}
