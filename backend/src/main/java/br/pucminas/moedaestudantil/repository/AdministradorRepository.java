package br.pucminas.moedaestudantil.repository;

import br.pucminas.moedaestudantil.model.Administrador;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface AdministradorRepository extends JpaRepository<Administrador, Long> {

    Optional<Administrador> findByIdAndAtivoTrue(Long id);
}
