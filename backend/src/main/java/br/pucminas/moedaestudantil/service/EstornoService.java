package br.pucminas.moedaestudantil.service;

import br.pucminas.moedaestudantil.model.Estorno;
import br.pucminas.moedaestudantil.model.Transacao;
import br.pucminas.moedaestudantil.repository.TransacaoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Gera a operação compensatória de uma transação (funcionalidade 2.6): as moedas voltam no sentido inverso e a
 * transação original é preservada e referenciada. Sempre roda dentro da transação de quem pediu o estorno.
 */
@Service
public class EstornoService {

    private final TransacaoRepository transacaoRepository;

    public EstornoService(TransacaoRepository transacaoRepository) {
        this.transacaoRepository = transacaoRepository;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public Estorno compensar(Transacao original, String motivo) {
        Estorno estorno = new Estorno(original, motivo);
        if (estorno.getContaOrigem() != null) {
            estorno.getContaOrigem().debitar(estorno.getValor());
        }
        if (estorno.getContaDestino() != null) {
            estorno.getContaDestino().creditar(estorno.getValor());
        }
        return transacaoRepository.save(estorno);
    }
}
