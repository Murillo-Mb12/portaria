package com.portaria.dtos;

import java.time.LocalDateTime;

public record MoradorResponse(
        Long id,
        String nome,
        String unidade,
        String cpf,
        LocalDateTime desligadoEm) {  // vazio = morador ativo
}
