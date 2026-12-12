package br.pucminas.moedaestudantil.repository;

import br.pucminas.moedaestudantil.model.ResgateVantagem;
import br.pucminas.moedaestudantil.model.resgate.SituacaoResgate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/** Consultas do ciclo de vida dos resgates (funcionalidade 2.3). */
public interface ResgateVantagemRepository extends JpaRepository<ResgateVantagem, Long> {

    Optional<ResgateVantagem> findByCodigoCupom(String codigoCupom);

    /** Resgates do aluno, do mais recente para o mais antigo. */
    @Query("""
            select r from ResgateVantagem r, Aluno a
            where a.id = :alunoId and r.contaOrigem = a.conta
            order by r.dataHora desc, r.id desc
            """)
    List<ResgateVantagem> findByAluno(Long alunoId);

    /** Resgates das vantagens da empresa, com o nome do aluno, para a conferência dos cupons. */
    @Query("""
            select new br.pucminas.moedaestudantil.repository.ResgateComAluno(r, a.nome)
            from ResgateVantagem r, Aluno a
            where r.vantagem.empresa.id = :empresaId and r.contaOrigem = a.conta
            order by r.dataHora desc, r.id desc
            """)
    List<ResgateComAluno> findByEmpresa(Long empresaId);

    /** Cupons ainda não utilizados cujo prazo já terminou (verificação diária). */
    List<ResgateVantagem> findBySituacaoAndValidoAteBefore(SituacaoResgate situacao, LocalDateTime limite);
}
