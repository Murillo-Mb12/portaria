package com.portaria.repositories;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.portaria.entities.Morador;

public interface MoradorRepository extends JpaRepository<Morador, Long> {

    // Ativos (uso diário) e desligados (consulta e levantamentos), em ordem alfabética
    List<Morador> findByDesligadoEmIsNullOrderByNomeAsc();

    List<Morador> findByDesligadoEmIsNotNullOrderByNomeAsc();

    Optional<Morador> findByCpf(String cpf);

    boolean existsByCpf(String cpf);

    boolean existsByCpfAndIdNot(String cpf, Long id);
}
