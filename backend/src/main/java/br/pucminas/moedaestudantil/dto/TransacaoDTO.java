package br.pucminas.moedaestudantil.dto;

import br.pucminas.moedaestudantil.model.CreditoSemestral;
import br.pucminas.moedaestudantil.model.EnvioMoedas;
import br.pucminas.moedaestudantil.model.Estorno;
import br.pucminas.moedaestudantil.model.Extrato;
import br.pucminas.moedaestudantil.model.ResgateVantagem;
import br.pucminas.moedaestudantil.model.Transacao;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.LocalDateTime;

/**
 * Uma movimentação de moedas. Os campos específicos de cada tipo ficam fora do JSON nos demais tipos.
 *
 * @param entrada     verdadeiro quando as moedas entraram na conta consultada; nulo fora do extrato
 * @param contraparte no estorno, quem devolveu ou recebeu as moedas, do ponto de vista da conta consultada
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record TransacaoDTO(
        Long id,
        Tipo tipo,
        LocalDateTime dataHora,
        int valor,
        Boolean entrada,
        String descricao,
        String semestre,
        String professor,
        String aluno,
        String motivo,
        String vantagem,
        String empresa,
        String codigoCupom,
        String situacao,
        String situacaoDescricao,
        LocalDateTime validoAte,
        Long transacaoOriginalId,
        String contraparte) {

    public enum Tipo {
        CREDITO_SEMESTRAL,
        ENVIO_MOEDAS,
        RESGATE_VANTAGEM,
        ESTORNO
    }

    /** Linha do extrato (RN08), com os nomes de quem enviou e de quem recebeu. */
    public static TransacaoDTO from(Transacao transacao, Extrato extrato) {
        return montar(transacao, extrato.isEntrada(transacao), extrato.getTitular(transacao.getContaOrigem()),
                extrato.getTitular(transacao.getContaDestino()));
    }

    /** Confirmação de um envio, resgate ou estorno: quem chamou a API já conhece as partes envolvidas. */
    public static TransacaoDTO from(Transacao transacao) {
        return montar(transacao, null, null, null);
    }

    private static TransacaoDTO montar(Transacao t, Boolean entrada, String titularOrigem, String titularDestino) {
        return switch (t) {
            case CreditoSemestral credito -> new TransacaoDTO(t.getId(), Tipo.CREDITO_SEMESTRAL, t.getDataHora(), t.getValor(),
                    entrada, t.getDescricao(), credito.getSemestre(), null, null, null, null, null, null,
                    null, null, null, null, null);
            case EnvioMoedas envio -> new TransacaoDTO(t.getId(), Tipo.ENVIO_MOEDAS, t.getDataHora(), t.getValor(),
                    entrada, t.getDescricao(), null, titularOrigem, titularDestino, envio.getMotivo(), null, null, null,
                    null, null, null, null, null);
            case ResgateVantagem resgate -> new TransacaoDTO(t.getId(), Tipo.RESGATE_VANTAGEM, t.getDataHora(), t.getValor(),
                    entrada, t.getDescricao(), null, null, titularOrigem, null, resgate.getVantagem().getNome(),
                    resgate.getVantagem().getEmpresa().getNome(), resgate.getCodigoCupom(),
                    resgate.getSituacao().name(), resgate.getSituacao().getDescricao(), resgate.getValidoAte(), null, null);
            case Estorno estorno -> new TransacaoDTO(t.getId(), Tipo.ESTORNO, t.getDataHora(), t.getValor(),
                    entrada, t.getDescricao(), null, null, null, estorno.getMotivo(), null, null, null,
                    null, null, null, estorno.getTransacaoOriginal().getId(),
                    Boolean.TRUE.equals(entrada) ? titularOrigem : titularDestino);
            default -> throw new IllegalArgumentException("Tipo de transação desconhecido: " + t.getClass());
        };
    }
}
