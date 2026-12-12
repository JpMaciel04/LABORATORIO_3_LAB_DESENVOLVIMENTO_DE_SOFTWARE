package br.pucminas.moedaestudantil.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/** Evento temporal do ciclo de vida do resgate: Aguardando utilização → Expirado (funcionalidade 2.3). */
@Component
public class ResgateExpiracaoScheduler {

    private static final Logger log = LoggerFactory.getLogger(ResgateExpiracaoScheduler.class);

    private final ResgateService resgateService;

    public ResgateExpiracaoScheduler(ResgateService resgateService) {
        this.resgateService = resgateService;
    }

    @Scheduled(cron = "${app.resgates.expiracao-cron}")
    public void executar() {
        int expirados = resgateService.expirarVencidos(LocalDateTime.now());
        if (expirados > 0) {
            log.info("{} cupom(ns) expirado(s).", expirados);
        }
    }
}
