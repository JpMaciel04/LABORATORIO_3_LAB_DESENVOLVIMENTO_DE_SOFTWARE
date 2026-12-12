package br.pucminas.moedaestudantil.model;

/** Perfil de acesso do usuário; os nomes coincidem com o discriminador da tabela usuario. */
public enum Perfil {
    ALUNO,
    PROFESSOR,
    EMPRESA,
    /** Release 3: administra o histórico de operações e realiza estornos (funcionalidade 2.6). */
    ADMINISTRADOR
}
