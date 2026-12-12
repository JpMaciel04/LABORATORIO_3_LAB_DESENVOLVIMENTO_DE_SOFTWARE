package br.pucminas.moedaestudantil.service.operacao;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/** Efetiva os envios agendados cuja data chegou (mais um solicitante do mesmo Invoker - funcionalidade 2.6). */
@Component
public class OperacaoAgendadaScheduler {

    private static final Logger log = LoggerFactory.getLogger(OperacaoAgendadaScheduler.class);

    private final ExecutorOperacoes executor;

    public OperacaoAgendadaScheduler(ExecutorOperacoes executor) {
        this.executor = executor;
    }

    @Scheduled(cron = "${app.operacoes.cron}")
    public void executar() {
        int efetivadas = executor.efetivarAgendadas(LocalDateTime.now());
        if (efetivadas > 0) {
            log.info("{} operação(ões) agendada(s) efetivada(s).", efetivadas);
        }
    }
}
