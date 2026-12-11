package com.portaria.repositories;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import com.portaria.entities.Visitante;

public interface VisitanteRepository extends JpaRepository<Visitante, Long> {

    // Ativos (uso diário) e desativados, em ordem alfabética, já com os moradores de cada um (um SELECT só)
    @EntityGraph(attributePaths = "moradores")
    List<Visitante> findByDesativadoEmIsNullOrderByNomeAsc();

    @EntityGraph(attributePaths = "moradores")
    List<Visitante> findByDesativadoEmIsNotNullOrderByNomeAsc();

    Optional<Visitante> findByDocumento(String documento);

    boolean existsByDocumentoAndIdNot(String documento, Long id);
}
