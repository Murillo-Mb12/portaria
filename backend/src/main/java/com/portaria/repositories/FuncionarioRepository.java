package com.portaria.repositories;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.portaria.entities.Funcionario;
import com.portaria.entities.enums.Perfil;

public interface FuncionarioRepository extends JpaRepository<Funcionario, Long> {

    // Ativos e desativados (o desativado não entra mais no sistema, mas o cadastro fica guardado)
    List<Funcionario> findByDesativadoEmIsNullOrderByNomeAsc();

    List<Funcionario> findByDesativadoEmIsNotNullOrderByNomeAsc();

    Optional<Funcionario> findByUsuario(String usuario);

    boolean existsByUsuarioAndIdNot(String usuario, Long id);

    // Quantos funcionários ATIVOS têm este perfil (para nunca ficar sem administrador)
    long countByPerfilAndDesativadoEmIsNull(Perfil perfil);
}
