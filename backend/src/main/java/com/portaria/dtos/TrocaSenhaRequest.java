package com.portaria.dtos;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Troca da própria senha (obrigatória no primeiro login com senha provisória). */
public record TrocaSenhaRequest(
        @NotBlank(message = "Informe a senha atual")
        @Size(max = 100, message = "Senha atual incorreta.")
        String senhaAtual,

        @NotBlank(message = "Informe a nova senha")
        @Pattern(regexp = ValidationPatterns.SENHA,
                message = "A senha deve ter pelo menos 8 caracteres, com letras e números")
        String novaSenha) {
}
