package br.pucminas.moedaestudantil.service.operacao;

import br.pucminas.moedaestudantil.exception.RecursoNaoEncontradoException;
import br.pucminas.moedaestudantil.model.RegistroOperacao;
import br.pucminas.moedaestudantil.model.StatusOperacao;
import br.pucminas.moedaestudantil.repository.RegistroOperacaoRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Invoker do padrão Command (funcionalidade 2.6). Registra cada operação antes de executá-la, executa o comando
 * sem conhecer seu tipo e grava o resultado: efetivada (com a transação gerada) ou falha (com o motivo). Quem
 * solicita (controller, agendador ou administrador) não interfere na forma de executar.
 *
 * <p>Cada etapa roda em uma transação própria ({@link TransactionTemplate}): se o comando falhar, as movimentações
 * de moedas são desfeitas, mas o registro da falha permanece no histórico.
 */
@Service
public class ExecutorOperacoes {

    private static final Logger log = LoggerFactory.getLogger(ExecutorOperacoes.class);

    private final RegistroOperacaoRepository repository;
    private final FabricaComandos fabrica;
    private final TransactionTemplate transacao;

    public ExecutorOperacoes(RegistroOperacaoRepository repository, FabricaComandos fabrica, TransactionTemplate transacao) {
        this.repository = repository;
        this.fabrica = fabrica;
        this.transacao = transacao;
    }

    /** Grava a operação como Pendente e, se não for agendada, efetiva em seguida. */
    public RegistroOperacao registrar(RegistroOperacao novo) {
        RegistroOperacao registro = transacao.execute(status -> repository.save(novo));
        if (registro.aguardaAgendamento(LocalDateTime.now())) {
            return registro;
        }
        return efetivar(registro.getId());
    }

    /** Pendente → Em execução → Efetivada | Falhou. Em caso de falha a exceção é repassada a quem pediu. */
    public RegistroOperacao efetivar(Long registroId) {
        try {
            return transacao.execute(status -> {
                RegistroOperacao registro = buscar(registroId);
                registro.iniciar();
                OperacaoCommand comando = fabrica.criar(registro);
                registro.efetivar(comando.executar());
                return registro;
            });
        } catch (RuntimeException e) {
            registrarFalha(registroId, e);
            throw e;
        }
    }

    /** Valida o estorno sem registrar nada; se permitido, registra a operação de estorno e a efetiva. */
    public RegistroOperacao estornar(Long registroId, Function<RegistroOperacao, RegistroOperacao> criarEstorno) {
        RegistroOperacao estorno = transacao.execute(status -> {
            RegistroOperacao original = buscar(registroId);
            original.verificarEstornavel();
            fabrica.criar(original).validarEstorno();
            return repository.save(criarEstorno.apply(original));
        });
        return efetivar(estorno.getId());
    }

    /** Pendente → Cancelada. A verificação de quem pode cancelar fica com o chamador. */
    public RegistroOperacao cancelar(Long registroId, Consumer<RegistroOperacao> verificarPermissao) {
        return transacao.execute(status -> {
            RegistroOperacao registro = buscar(registroId);
            verificarPermissao.accept(registro);
            registro.cancelar();
            return registro;
        });
    }

    /** Efetiva as operações agendadas cuja data chegou. Uma falha não impede as demais. */
    public int efetivarAgendadas(LocalDateTime agora) {
        List<RegistroOperacao> vencidas = repository
                .findByStatusAndAgendadaParaLessThanEqualOrderByAgendadaParaAsc(StatusOperacao.PENDENTE, agora);
        int efetivadas = 0;
        for (RegistroOperacao registro : vencidas) {
            try {
                efetivar(registro.getId());
                efetivadas++;
            } catch (RuntimeException e) {
                log.warn("Operação agendada {} não pôde ser efetivada: {}", registro.getId(), e.getMessage());
            }
        }
        return efetivadas;
    }

    private void registrarFalha(Long registroId, RuntimeException causa) {
        try {
            transacao.executeWithoutResult(status -> repository.findById(registroId)
                    .filter(r -> r.getStatus() == StatusOperacao.PENDENTE || r.getStatus() == StatusOperacao.EM_EXECUCAO)
                    .ifPresent(r -> r.falhar(mensagemDe(causa))));
        } catch (RuntimeException e) {
            log.error("Não foi possível registrar a falha da operação {}", registroId, e);
        }
    }

    private static String mensagemDe(RuntimeException causa) {
        if (causa instanceof ConcurrencyFailureException) {
            return "O saldo foi alterado por outra operação ao mesmo tempo.";
        }
        return causa.getMessage();
    }

    private RegistroOperacao buscar(Long registroId) {
        return repository.findById(registroId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Operação " + registroId + " não encontrada."));
    }
}
