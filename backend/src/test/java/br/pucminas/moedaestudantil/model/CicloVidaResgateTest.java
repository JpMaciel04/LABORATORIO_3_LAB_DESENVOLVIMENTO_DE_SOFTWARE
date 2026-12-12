package br.pucminas.moedaestudantil.model;

import br.pucminas.moedaestudantil.DadosDeTeste;
import br.pucminas.moedaestudantil.exception.TransicaoInvalidaException;
import br.pucminas.moedaestudantil.model.resgate.SituacaoResgate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Padrão State (funcionalidade 2.3): transições permitidas e recusadas do ResgateVantagem, sem Spring nem banco. */
class CicloVidaResgateTest {

    private EmpresaParceira empresa;
    private ResgateVantagem resgate;

    @BeforeEach
    void setUp() {
        empresa = DadosDeTeste.empresa("cantina@email.com", "11222333000181");
        ReflectionTestUtils.setField(empresa, "id", 1L);
        Aluno aluno = DadosDeTeste.aluno("joana@email.com", "12345678909", new InstituicaoEnsino());
        Vantagem vantagem = new Vantagem(empresa, "Almoço", "Almoço no restaurante", "/api/fotos/a.png", 30);
        resgate = new ResgateVantagem(aluno, vantagem, "ABCD-EFGH-JKLM");
    }

    @Test
    void comecaSolicitadoEPassaAAguardandoUtilizacaoQuandoOCupomEGerado() {
        assertThat(resgate.getSituacao()).isEqualTo(SituacaoResgate.SOLICITADO);

        resgate.cupomGerado(30);

        assertThat(resgate.getSituacao()).isEqualTo(SituacaoResgate.AGUARDANDO_UTILIZACAO);
        assertThat(resgate.getValidoAte()).isEqualTo(resgate.getDataHora().plusDays(30));
    }

    @Test
    void solicitadoNaoPodeSerConfirmadoNemExpirado() {
        assertThatThrownBy(() -> resgate.confirmar(empresa, LocalDateTime.now()))
                .isInstanceOf(TransicaoInvalidaException.class);
        assertThatThrownBy(() -> resgate.expirar(LocalDateTime.now()))
                .isInstanceOf(TransicaoInvalidaException.class);
    }

    @Test
    void empresaDonaConfirmaDentroDoPrazo() {
        resgate.cupomGerado(30);
        LocalDateTime agora = LocalDateTime.now();

        resgate.confirmar(empresa, agora);

        assertThat(resgate.getSituacao()).isEqualTo(SituacaoResgate.CONFIRMADO);
        assertThat(resgate.getDataUtilizacao()).isEqualTo(agora);
    }

    @Test
    void confirmadoEFinalENaoVoltaParaNenhumOutroEstado() {
        resgate.cupomGerado(30);
        resgate.confirmar(empresa, LocalDateTime.now());

        assertThat(resgate.getSituacao().estado().isFinal()).isTrue();
        assertThat(resgate.permiteCancelamento()).isFalse();
        assertThatThrownBy(() -> resgate.cancelar("Desisti")).isInstanceOf(TransicaoInvalidaException.class)
                .hasMessageContaining("confirmado");
        assertThatThrownBy(() -> resgate.confirmar(empresa, LocalDateTime.now())).isInstanceOf(TransicaoInvalidaException.class);
        assertThatThrownBy(() -> resgate.cupomGerado(30)).isInstanceOf(TransicaoInvalidaException.class);
        assertThat(resgate.getSituacao()).isEqualTo(SituacaoResgate.CONFIRMADO);
    }

    @Test
    void outraEmpresaNaoConfirmaOCupom() {
        resgate.cupomGerado(30);
        EmpresaParceira outra = DadosDeTeste.empresa("outra@email.com", "11444777000161");
        ReflectionTestUtils.setField(outra, "id", 2L);

        assertThatThrownBy(() -> resgate.confirmar(outra, LocalDateTime.now()))
                .isInstanceOf(TransicaoInvalidaException.class);
        assertThat(resgate.getSituacao()).isEqualTo(SituacaoResgate.AGUARDANDO_UTILIZACAO);
    }

    @Test
    void cupomVencidoNaoPodeSerConfirmado() {
        resgate.cupomGerado(30);

        assertThatThrownBy(() -> resgate.confirmar(empresa, resgate.getValidoAte().plusMinutes(1)))
                .isInstanceOf(TransicaoInvalidaException.class).hasMessageContaining("venceu");
    }

    @Test
    void aguardandoUtilizacaoPodeSerCancelado() {
        resgate.cupomGerado(30);

        resgate.cancelar("Cancelado pelo aluno.");

        assertThat(resgate.getSituacao()).isEqualTo(SituacaoResgate.CANCELADO);
        assertThat(resgate.getMotivoCancelamento()).isEqualTo("Cancelado pelo aluno.");
        assertThatThrownBy(() -> resgate.cancelar("De novo")).isInstanceOf(TransicaoInvalidaException.class);
    }

    @Test
    void expiraSomenteDepoisDoPrazo() {
        resgate.cupomGerado(30);

        assertThatThrownBy(() -> resgate.expirar(resgate.getValidoAte().minusMinutes(1)))
                .isInstanceOf(TransicaoInvalidaException.class);

        resgate.expirar(resgate.getValidoAte().plusMinutes(1));

        assertThat(resgate.getSituacao()).isEqualTo(SituacaoResgate.EXPIRADO);
        assertThatThrownBy(() -> resgate.confirmar(empresa, LocalDateTime.now())).isInstanceOf(TransicaoInvalidaException.class);
        assertThatThrownBy(() -> resgate.cancelar("Tarde demais")).isInstanceOf(TransicaoInvalidaException.class);
    }
}
