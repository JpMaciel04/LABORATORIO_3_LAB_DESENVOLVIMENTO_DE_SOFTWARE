package br.pucminas.moedaestudantil.model;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/** Usuário responsável pelas operações administrativas de estorno (funcionalidade 2.6). Não possui conta de moedas. */
@Entity
@Table(name = "administrador")
@DiscriminatorValue("ADMINISTRADOR")
public class Administrador extends Usuario {

    @Override
    public Perfil getPerfil() {
        return Perfil.ADMINISTRADOR;
    }
}
