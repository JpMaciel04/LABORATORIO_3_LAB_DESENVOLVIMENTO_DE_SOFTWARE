package br.pucminas.moedaestudantil.controller;

import br.pucminas.moedaestudantil.DadosDeTeste;
import br.pucminas.moedaestudantil.model.Administrador;
import br.pucminas.moedaestudantil.model.Aluno;
import br.pucminas.moedaestudantil.model.EmpresaParceira;
import br.pucminas.moedaestudantil.model.Professor;
import br.pucminas.moedaestudantil.model.RegistroOperacao;
import br.pucminas.moedaestudantil.model.StatusOperacao;
import br.pucminas.moedaestudantil.model.TipoOperacao;
import br.pucminas.moedaestudantil.model.Vantagem;
import br.pucminas.moedaestudantil.repository.AdministradorRepository;
import br.pucminas.moedaestudantil.repository.AlunoRepository;
import br.pucminas.moedaestudantil.repository.EmpresaParceiraRepository;
import br.pucminas.moedaestudantil.repository.ProfessorRepository;
import br.pucminas.moedaestudantil.repository.RegistroOperacaoRepository;
import br.pucminas.moedaestudantil.repository.VantagemRepository;
import br.pucminas.moedaestudantil.security.JwtService;
import br.pucminas.moedaestudantil.service.operacao.ExecutorOperacoes;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Histórico, agendamento, cancelamento e estorno de operações (funcionalidade 2.6 - padrão Command). */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"h2", "teste"})
@Transactional
class OperacaoControllerTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private ProfessorRepository professorRepository;
    @Autowired
    private AlunoRepository alunoRepository;
    @Autowired
    private EmpresaParceiraRepository empresaParceiraRepository;
    @Autowired
    private VantagemRepository vantagemRepository;
    @Autowired
    private AdministradorRepository administradorRepository;
    @Autowired
    private RegistroOperacaoRepository registroRepository;
    @Autowired
    private ExecutorOperacoes executor;
    @Autowired
    private JwtService jwtService;

    private Professor professor;
    private Aluno aluno;
    private EmpresaParceira empresa;
    private Vantagem vantagem;
    private Administrador administrador;

    @BeforeEach
    void setUp() {
        professor = professorDe("ana.souza@pucminas.br");
        professor.getConta().creditar(100);
        aluno = alunoRepository.save(DadosDeTeste.aluno("joana@email.com", "12345678909", professor.getInstituicao()));
        empresa = empresaParceiraRepository.save(DadosDeTeste.empresa("contato@cantina.com", "11222333000181"));
        vantagem = vantagemRepository.save(new Vantagem(empresa, "Almoço", "Almoço no restaurante", "/api/fotos/a.png", 30));
        administrador = administradorRepository.findAll().getFirst();
    }

    @Test
    void envioImediatoFicaRegistradoComoEfetivado() throws Exception {
        enviar(40).andExpect(status().isCreated());

        mockMvc.perform(get("/api/operacoes").with(comoProfessor()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].tipo").value("ENVIO_MOEDAS"))
                .andExpect(jsonPath("$[0].status").value("EFETIVADA"))
                .andExpect(jsonPath("$[0].aluno").value("Joana Silva"))
                .andExpect(jsonPath("$[0].solicitante").value("Ana Paula Souza"))
                .andExpect(jsonPath("$[0].estornavel").value(true));
    }

    @Test
    void operacaoRecusadaFicaRegistradaComoFalhaENaoMovimentaMoedas() throws Exception {
        enviar(1000).andExpect(status().isUnprocessableEntity());

        List<RegistroOperacao> registros = registroRepository.findAll();
        assertThat(registros).hasSize(1);
        assertThat(registros.getFirst().getStatus()).isEqualTo(StatusOperacao.FALHOU);
        assertThat(registros.getFirst().getMotivoFalha()).contains("Saldo insuficiente");
        assertThat(registros.getFirst().getTransacao()).isNull();
    }

    @Test
    void envioAgendadoFicaPendenteEPodeSerCanceladoAntesDaData() throws Exception {
        long id = agendar(30, LocalDateTime.now().plusDays(1)).get("id").asLong();
        assertThat(professor.getConta().getSaldo()).isEqualTo(100);

        mockMvc.perform(post("/api/operacoes/{id}/cancelamento", id).with(comoProfessor()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELADA"));
        mockMvc.perform(post("/api/operacoes/{id}/cancelamento", id).with(comoProfessor()))
                .andExpect(status().isUnprocessableEntity());

        assertThat(executor.efetivarAgendadas(LocalDateTime.now().plusDays(2))).isZero();
        assertThat(professor.getConta().getSaldo()).isEqualTo(100);
    }

    @Test
    void envioAgendadoEEfetivadoQuandoADataChega() throws Exception {
        long id = agendar(30, LocalDateTime.now().plusDays(1)).get("id").asLong();

        assertThat(executor.efetivarAgendadas(LocalDateTime.now())).isZero();
        assertThat(executor.efetivarAgendadas(LocalDateTime.now().plusDays(1).plusMinutes(1))).isEqualTo(1);

        RegistroOperacao registro = registroRepository.findById(id).orElseThrow();
        assertThat(registro.getStatus()).isEqualTo(StatusOperacao.EFETIVADA);
        assertThat(professor.getConta().getSaldo()).isEqualTo(70);
        assertThat(aluno.getConta().getSaldo()).isEqualTo(30);

        mockMvc.perform(post("/api/operacoes/{id}/cancelamento", id).with(comoProfessor()))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.mensagem").value("A operação já foi efetivada: não pode ser cancelada, apenas estornada."));
    }

    @Test
    void agendamentoExigeDataFutura() throws Exception {
        agendarRequisicao(30, LocalDateTime.now().minusHours(1)).andExpect(status().isBadRequest());
    }

    @Test
    void somenteOSolicitanteOuOAdministradorCancelam() throws Exception {
        long id = agendar(30, LocalDateTime.now().plusDays(1)).get("id").asLong();
        Professor outro = professorDe("carlos.lima@pucminas.br");

        mockMvc.perform(post("/api/operacoes/{id}/cancelamento", id).with(DadosDeTeste.autenticadoComo(outro, jwtService)))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/operacoes/{id}/cancelamento", id).with(comoAdministrador()))
                .andExpect(status().isOk());
    }

    @Test
    void estornoDeEnvioDevolveAsMoedasEPreservaAOperacaoOriginal() throws Exception {
        enviar(40).andExpect(status().isCreated());
        long originalId = registroRepository.findAll().getFirst().getId();

        String corpo = estornar(originalId, "Envio feito ao aluno errado")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tipo").value("ESTORNO"))
                .andExpect(jsonPath("$.status").value("EFETIVADA"))
                .andExpect(jsonPath("$.operacaoOriginalId").value(originalId))
                .andReturn().getResponse().getContentAsString();
        long estornoId = objectMapper.readTree(corpo).get("id").asLong();

        RegistroOperacao original = registroRepository.findById(originalId).orElseThrow();
        assertThat(original.getStatus()).isEqualTo(StatusOperacao.ESTORNADA);
        assertThat(original.getEstornadaPor().getId()).isEqualTo(estornoId);
        assertThat(original.getTransacao()).isNotNull();
        assertThat(professor.getConta().getSaldo()).isEqualTo(100);
        assertThat(aluno.getConta().getSaldo()).isZero();

        mockMvc.perform(get("/api/transacoes/extrato").with(comoAluno()))
                .andExpect(jsonPath("$.transacoes", hasSize(2)))
                .andExpect(jsonPath("$.transacoes[0].tipo").value("ESTORNO"))
                .andExpect(jsonPath("$.transacoes[0].entrada").value(false))
                .andExpect(jsonPath("$.transacoes[0].contraparte").value("Ana Paula Souza"))
                .andExpect(jsonPath("$.transacoes[1].tipo").value("ENVIO_MOEDAS"));
    }

    @Test
    void estornoERecusadoQuandoOAlunoJaGastouAsMoedas() throws Exception {
        enviar(40).andExpect(status().isCreated());
        long envioId = registroRepository.findAll().getFirst().getId();
        mockMvc.perform(post("/api/transacoes/resgates/{id}", vantagem.getId()).with(comoAluno()))
                .andExpect(status().isCreated());

        estornar(envioId, "Engano").andExpect(status().isUnprocessableEntity());

        assertThat(registroRepository.findById(envioId).orElseThrow().getStatus()).isEqualTo(StatusOperacao.EFETIVADA);
        assertThat(registroRepository.findAll()).noneMatch(r -> r.getTipo() == TipoOperacao.ESTORNO);
    }

    @Test
    void estornoDeResgateCancelaOResgateEDevolveAsMoedasAoAluno() throws Exception {
        aluno.getConta().creditar(50);
        mockMvc.perform(post("/api/transacoes/resgates/{id}", vantagem.getId()).with(comoAluno()))
                .andExpect(status().isCreated());
        RegistroOperacao resgate = registroRepository.findAll().getFirst();
        assertThat(aluno.getConta().getSaldo()).isEqualTo(20);

        estornar(resgate.getId(), "Empresa encerrou a parceria").andExpect(status().isCreated());

        assertThat(aluno.getConta().getSaldo()).isEqualTo(50);
        mockMvc.perform(get("/api/transacoes/resgates").with(comoAluno()))
                .andExpect(jsonPath("$[0].situacao").value("CANCELADO"))
                .andExpect(jsonPath("$[0].motivoCancelamento").value("Empresa encerrou a parceria"));
    }

    @Test
    void resgateComCupomJaUtilizadoNaoPodeSerEstornado() throws Exception {
        aluno.getConta().creditar(50);
        String corpo = mockMvc.perform(post("/api/transacoes/resgates/{id}", vantagem.getId()).with(comoAluno()))
                .andReturn().getResponse().getContentAsString();
        String codigo = objectMapper.readTree(corpo).get("codigoCupom").asText();
        mockMvc.perform(post("/api/cupons/{codigo}/confirmacao", codigo).with(DadosDeTeste.autenticadoComo(empresa, jwtService)))
                .andExpect(status().isOk());

        estornar(registroRepository.findAll().getFirst().getId(), "Engano")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.mensagem").value(org.hamcrest.Matchers.containsString("confirmado")));
    }

    @Test
    void umEstornoNaoPodeSerEstornadoNemAOriginalDuasVezes() throws Exception {
        enviar(40).andExpect(status().isCreated());
        long originalId = registroRepository.findAll().getFirst().getId();
        String corpo = estornar(originalId, "Engano").andReturn().getResponse().getContentAsString();
        long estornoId = objectMapper.readTree(corpo).get("id").asLong();

        estornar(estornoId, "Desfazer o estorno").andExpect(status().isUnprocessableEntity());
        estornar(originalId, "De novo").andExpect(status().isUnprocessableEntity());
    }

    @Test
    void somenteOAdministradorEstorna() throws Exception {
        enviar(40).andExpect(status().isCreated());
        long id = registroRepository.findAll().getFirst().getId();

        mockMvc.perform(post("/api/operacoes/{id}/estorno", id).with(comoProfessor())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"motivo\":\"Engano\"}"))
                .andExpect(status().isForbidden());
        estornar(id, " ").andExpect(status().isBadRequest());
    }

    @Test
    void administradorVeTodasAsOperacoesECadaUsuarioApenasAsSuas() throws Exception {
        enviar(40).andExpect(status().isCreated());
        mockMvc.perform(post("/api/transacoes/resgates/{id}", vantagem.getId()).with(comoAluno()))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/operacoes").with(comoAdministrador())).andExpect(jsonPath("$", hasSize(2)));
        mockMvc.perform(get("/api/operacoes").with(comoProfessor())).andExpect(jsonPath("$", hasSize(1)));
        mockMvc.perform(get("/api/operacoes").with(comoAluno()))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].tipo").value("RESGATE_VANTAGEM"));
        mockMvc.perform(get("/api/operacoes").with(DadosDeTeste.autenticadoComo(empresa, jwtService)))
                .andExpect(status().isForbidden());
    }

    private ResultActions enviar(int valor) throws Exception {
        Map<String, Object> corpo = Map.of("alunoId", aluno.getId(), "valor", valor, "motivo", "Participação em aula");
        return mockMvc.perform(post("/api/transacoes/envios").with(comoProfessor()).contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(corpo)));
    }

    private JsonNode agendar(int valor, LocalDateTime data) throws Exception {
        String corpo = agendarRequisicao(valor, data)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDENTE"))
                .andExpect(jsonPath("$.cancelavel").value(true))
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(corpo);
    }

    private ResultActions agendarRequisicao(int valor, LocalDateTime data) throws Exception {
        Map<String, Object> corpo = new HashMap<>();
        corpo.put("alunoId", aluno.getId());
        corpo.put("valor", valor);
        corpo.put("motivo", "Participação em aula");
        corpo.put("agendadaPara", data.withNano(0).toString());
        return mockMvc.perform(post("/api/operacoes/envios").with(comoProfessor()).contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(corpo)));
    }

    private ResultActions estornar(long id, String motivo) throws Exception {
        return mockMvc.perform(post("/api/operacoes/{id}/estorno", id).with(comoAdministrador())
                .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(Map.of("motivo", motivo))));
    }

    private RequestPostProcessor comoProfessor() {
        return DadosDeTeste.autenticadoComo(professor, jwtService);
    }

    private RequestPostProcessor comoAluno() {
        return DadosDeTeste.autenticadoComo(aluno, jwtService);
    }

    private RequestPostProcessor comoAdministrador() {
        return DadosDeTeste.autenticadoComo(administrador, jwtService);
    }

    private Professor professorDe(String email) {
        return professorRepository.findAll().stream().filter(p -> p.getEmail().equals(email)).findFirst().orElseThrow();
    }
}
