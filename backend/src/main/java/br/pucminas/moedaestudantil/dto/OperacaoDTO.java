package br.pucminas.moedaestudantil.dto;

import br.pucminas.moedaestudantil.model.RegistroOperacao;
import br.pucminas.moedaestudantil.model.StatusOperacao;
import br.pucminas.moedaestudantil.model.TipoOperacao;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.LocalDateTime;

/**
 * Uma linha do histórico de operações (funcionalidade 2.6).
 *
 * @param cancelavel indica que a operação ainda está pendente
 * @param estornavel indica que a operação foi efetivada e é de um tipo que admite estorno; a regra específica
 *                   (saldo do aluno, situação do resgate) é conferida no momento do estorno
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record OperacaoDTO(
        Long id,
        TipoOperacao tipo,
        String tipoDescricao,
        StatusOperacao status,
        String statusDescricao,
        String solicitante,
        String perfilSolicitante,
        String aluno,
        String vantagem,
        Integer valor,
        String motivo,
        LocalDateTime registradaEm,
        LocalDateTime agendadaPara,
        LocalDateTime efetivadaEm,
        LocalDateTime canceladaEm,
        String motivoFalha,
        Long transacaoId,
        String descricaoTransacao,
        Long operacaoOriginalId,
        Long estornadaPorId,
        boolean cancelavel,
        boolean estornavel) {

    public static OperacaoDTO from(RegistroOperacao r) {
        return new OperacaoDTO(r.getId(), r.getTipo(), r.getTipo().getDescricao(), r.getStatus(),
                r.getStatus().getDescricao(), r.getSolicitante().getNome(), r.getSolicitante().getPerfil().name(),
                r.getAluno() == null ? null : r.getAluno().getNome(),
                r.getVantagem() == null ? null : r.getVantagem().getNome(),
                r.getValor(), r.getMotivo(), r.getRegistradaEm(), r.getAgendadaPara(), r.getEfetivadaEm(),
                r.getCanceladaEm(), r.getMotivoFalha(),
                r.getTransacao() == null ? null : r.getTransacao().getId(),
                r.getTransacao() == null ? null : r.getTransacao().getDescricao(),
                r.getOperacaoOriginal() == null ? null : r.getOperacaoOriginal().getId(),
                r.getEstornadaPor() == null ? null : r.getEstornadaPor().getId(),
                r.getStatus() == StatusOperacao.PENDENTE,
                r.getStatus() == StatusOperacao.EFETIVADA && r.getTipo() != TipoOperacao.ESTORNO);
    }
}
