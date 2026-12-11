package com.portaria.repositories;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import com.portaria.entities.Veiculo;

public interface VeiculoRepository extends JpaRepository<Veiculo, Long> {

    // Ativos (uso diário) e desativados, ordenados pela placa, já com as pessoas de cada veículo (um SELECT só)
    @EntityGraph(attributePaths = "pessoas")
    List<Veiculo> findByDesativadoEmIsNullOrderByPlacaAsc();

    @EntityGraph(attributePaths = "pessoas")
    List<Veiculo> findByDesativadoEmIsNotNullOrderByPlacaAsc();

    Optional<Veiculo> findByPlaca(String placa);

    boolean existsByPlacaAndIdNot(String placa, Long id);
}
