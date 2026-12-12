package br.pucminas.moedaestudantil.repository;

import br.pucminas.moedaestudantil.model.ResgateVantagem;

/** Resgate acompanhado do nome do aluno, sem carregar a entidade Aluno inteira. */
public record ResgateComAluno(ResgateVantagem resgate, String nomeAluno) {
}
