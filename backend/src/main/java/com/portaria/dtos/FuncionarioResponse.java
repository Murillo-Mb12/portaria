package com.portaria.dtos;

import java.time.LocalDateTime;

import com.portaria.entities.enums.Perfil;

// Repare: a senha NÃO sai na resposta. Esse é um dos motivos de usar DTOs.
// senhaProvisoria = true: o funcionário ainda não fez o primeiro acesso (precisa trocar a senha).
public record FuncionarioResponse(
        Long id,
        String nome,
        String usuario,
        Perfil perfil,
        boolean senhaProvisoria,
        LocalDateTime desativadoEm) {  // vazio = ativo; preenchido = não entra mais no sistema
}
