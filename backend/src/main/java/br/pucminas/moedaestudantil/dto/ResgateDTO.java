package br.pucminas.moedaestudantil.dto;

import br.pucminas.moedaestudantil.model.ResgateVantagem;
import br.pucminas.moedaestudantil.repository.ResgateComAluno;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.LocalDateTime;

/**
 * Um resgate e sua situação no ciclo de vida (funcionalidade 2.3).
 *
 * @param cancelavel verdadeiro quando o estado atual aceita o cancelamento pelo aluno
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ResgateDTO(
        Long id,
        LocalDateTime dataHora,
        int valor,
        String vantagem,
        String empresa,
        String aluno,
        String codigoCupom,
        String situacao,
        String situacaoDescricao,
        LocalDateTime validoAte,
        LocalDateTime dataUtilizacao,
        String motivoCancelamento,
        boolean cancelavel) {

    public static ResgateDTO from(ResgateVantagem resgate) {
        return montar(resgate, null);
    }

    public static ResgateDTO from(ResgateComAluno item) {
        return montar(item.resgate(), item.nomeAluno());
    }

    private static ResgateDTO montar(ResgateVantagem r, String aluno) {
        return new ResgateDTO(r.getId(), r.getDataHora(), r.getValor(), r.getVantagem().getNome(),
                r.getVantagem().getEmpresa().getNome(), aluno, r.getCodigoCupom(), r.getSituacao().name(),
                r.getSituacao().getDescricao(), r.getValidoAte(), r.getDataUtilizacao(), r.getMotivoCancelamento(),
                r.permiteCancelamento());
    }
}
