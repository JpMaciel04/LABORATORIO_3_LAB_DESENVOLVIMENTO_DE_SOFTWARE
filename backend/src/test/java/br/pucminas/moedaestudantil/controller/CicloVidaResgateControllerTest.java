package br.pucminas.moedaestudantil.controller;

import br.pucminas.moedaestudantil.DadosDeTeste;
import br.pucminas.moedaestudantil.model.Aluno;
import br.pucminas.moedaestudantil.model.EmpresaParceira;
import br.pucminas.moedaestudantil.model.InstituicaoEnsino;
import br.pucminas.moedaestudantil.model.Vantagem;
import br.pucminas.moedaestudantil.repository.AlunoRepository;
import br.pucminas.moedaestudantil.repository.EmpresaParceiraRepository;
import br.pucminas.moedaestudantil.repository.InstituicaoEnsinoRepository;
import br.pucminas.moedaestudantil.repository.ProfessorRepository;
import br.pucminas.moedaestudantil.repository.VantagemRepository;
import br.pucminas.moedaestudantil.security.JwtService;
import br.pucminas.moedaestudantil.service.ResgateService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Ciclo de vida dos resgates pela API (funcionalidade 2.3): cancelamento, confirmação e expiração. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"h2", "teste"})
@Transactional
class CicloVidaResgateControllerTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private AlunoRepository alunoRepository;
    @Autowired
    private EmpresaParceiraRepository empresaParceiraRepository;
    @Autowired
    private VantagemRepository vantagemRepository;
    @Autowired
    private InstituicaoEnsinoRepository instituicaoRepository;
    @Autowired
    private ProfessorRepository professorRepository;
    @Autowired
    private ResgateService resgateService;
    @Autowired
    private JwtService jwtService;

    private Aluno aluno;
    private EmpresaParceira empresa;
    private Vantagem vantagem;

    @BeforeEach
    void setUp() {
        InstituicaoEnsino instituicao = instituicaoRepository.findAll().getFirst();
        aluno = DadosDeTeste.aluno("joana@email.com", "12345678909", instituicao);
        aluno.getConta().creditar(100);
        aluno = alunoRepository.save(aluno);
        empresa = empresaParceiraRepository.save(DadosDeTeste.empresa("contato@cantina.com", "11222333000181"));
        vantagem = vantagemRepository.save(new Vantagem(empresa, "Almoço", "Almoço no restaurante", "/api/fotos/a.png", 30));
    }

    @Test
    void resgateNasceAguardandoUtilizacaoComValidade() throws Exception {
        mockMvc.perform(post("/api/transacoes/resgates/{id}", vantagem.getId()).with(comoAluno()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.situacao").value("AGUARDANDO_UTILIZACAO"))
                .andExpect(jsonPath("$.validoAte", notNullValue()));

        mockMvc.perform(get("/api/transacoes/resgates").with(comoAluno()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].cancelavel").value(true));
    }

    @Test
    void alunoCancelaECuponsCanceladosNaoAceitamNovoCancelamento() throws Exception {
        long resgateId = resgatar().get("id").asLong();
        assertThat(aluno.getConta().getSaldo()).isEqualTo(70);

        mockMvc.perform(post("/api/transacoes/resgates/{id}/cancelamento", resgateId).with(comoAluno()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tipo").value("ESTORNO"))
                .andExpect(jsonPath("$.transacaoOriginalId").value(resgateId));
        assertThat(aluno.getConta().getSaldo()).isEqualTo(100);

        mockMvc.perform(post("/api/transacoes/resgates/{id}/cancelamento", resgateId).with(comoAluno()))
                .andExpect(status().isUnprocessableEntity());

        mockMvc.perform(get("/api/transacoes/extrato").with(comoAluno()))
                .andExpect(jsonPath("$.saldoAtual").value(100))
                .andExpect(jsonPath("$.transacoes[0].tipo").value("ESTORNO"))
                .andExpect(jsonPath("$.transacoes[0].entrada").value(true))
                .andExpect(jsonPath("$.transacoes[1].situacao").value("CANCELADO"));
    }

    @Test
    void empresaConfirmaOCupomEDepoisOAlunoNaoPodeMaisCancelar() throws Exception {
        JsonNode resgate = resgatar();
        String codigo = resgate.get("codigoCupom").asText();

        mockMvc.perform(post("/api/cupons/{codigo}/confirmacao", codigo.toLowerCase()).with(comoEmpresa()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.situacao").value("CONFIRMADO"))
                .andExpect(jsonPath("$.dataUtilizacao", notNullValue()));

        mockMvc.perform(post("/api/cupons/{codigo}/confirmacao", codigo).with(comoEmpresa()))
                .andExpect(status().isUnprocessableEntity());
        mockMvc.perform(post("/api/transacoes/resgates/{id}/cancelamento", resgate.get("id").asLong()).with(comoAluno()))
                .andExpect(status().isUnprocessableEntity());

        mockMvc.perform(get("/api/cupons").with(comoEmpresa()))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].aluno").value("Joana Silva"))
                .andExpect(jsonPath("$[0].situacao").value("CONFIRMADO"));
    }

    @Test
    void outraEmpresaNaoEncontraOCupom() throws Exception {
        String codigo = resgatar().get("codigoCupom").asText();
        EmpresaParceira outra = empresaParceiraRepository.save(DadosDeTeste.empresa("outra@email.com", "11444777000161"));

        mockMvc.perform(post("/api/cupons/{codigo}/confirmacao", codigo).with(DadosDeTeste.autenticadoComo(outra, jwtService)))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/cupons").with(DadosDeTeste.autenticadoComo(outra, jwtService)))
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void cupomVencidoExpiraENaoPodeMaisSerConfirmado() throws Exception {
        String codigo = resgatar().get("codigoCupom").asText();

        assertThat(resgateService.expirarVencidos(LocalDateTime.now())).isZero();
        assertThat(resgateService.expirarVencidos(LocalDateTime.now().plusDays(31))).isEqualTo(1);

        mockMvc.perform(post("/api/cupons/{codigo}/confirmacao", codigo).with(comoEmpresa()))
                .andExpect(status().isUnprocessableEntity());
        mockMvc.perform(get("/api/transacoes/resgates").with(comoAluno()))
                .andExpect(jsonPath("$[0].situacao").value("EXPIRADO"))
                .andExpect(jsonPath("$[0].cancelavel").value(false));
        assertThat(aluno.getConta().getSaldo()).isEqualTo(70);
    }

    @Test
    void somenteAEmpresaConfereCuponsESomenteOAlunoCancela() throws Exception {
        long resgateId = resgatar().get("id").asLong();
        RequestPostProcessor professor = DadosDeTeste.autenticadoComo(professorRepository.findAll().getFirst(), jwtService);

        mockMvc.perform(get("/api/cupons").with(comoAluno())).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/cupons").with(professor)).andExpect(status().isForbidden());
        mockMvc.perform(post("/api/transacoes/resgates/{id}/cancelamento", resgateId).with(comoEmpresa()))
                .andExpect(status().isForbidden());
    }

    @Test
    void alunoNaoCancelaResgateDeOutroAluno() throws Exception {
        long resgateId = resgatar().get("id").asLong();
        Aluno outro = alunoRepository.save(DadosDeTeste.aluno("pedro@email.com", "11144477735", aluno.getInstituicao()));

        mockMvc.perform(post("/api/transacoes/resgates/{id}/cancelamento", resgateId)
                        .with(DadosDeTeste.autenticadoComo(outro, jwtService)))
                .andExpect(status().isNotFound());
    }

    private JsonNode resgatar() throws Exception {
        String corpo = mockMvc.perform(post("/api/transacoes/resgates/{id}", vantagem.getId()).with(comoAluno()))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(corpo);
    }

    private RequestPostProcessor comoAluno() {
        return DadosDeTeste.autenticadoComo(aluno, jwtService);
    }

    private RequestPostProcessor comoEmpresa() {
        return DadosDeTeste.autenticadoComo(empresa, jwtService);
    }
}
