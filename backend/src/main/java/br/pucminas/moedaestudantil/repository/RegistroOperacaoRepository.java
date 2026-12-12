package br.pucminas.moedaestudantil.repository;

import br.pucminas.moedaestudantil.model.RegistroOperacao;
import br.pucminas.moedaestudantil.model.StatusOperacao;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/** Histórico de operações (funcionalidade 2.6). */
public interface RegistroOperacaoRepository extends JpaRepository<RegistroOperacao, Long> {

    List<RegistroOperacao> findAllByOrderByRegistradaEmDescIdDesc();

    List<RegistroOperacao> findBySolicitanteIdOrderByRegistradaEmDescIdDesc(Long solicitanteId);

    /** Operações agendadas cuja data de efetivação já chegou. */
    List<RegistroOperacao> findByStatusAndAgendadaParaLessThanEqualOrderByAgendadaParaAsc(StatusOperacao status, LocalDateTime limite);

    /** A operação que gerou uma transação (usado para localizar o registro de um resgate). */
    Optional<RegistroOperacao> findByTransacaoId(Long transacaoId);
}
