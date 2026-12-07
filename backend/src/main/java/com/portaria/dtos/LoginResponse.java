package com.portaria.dtos;

import com.portaria.entities.enums.Perfil;

/**
 * Dados de quem entrou + o token que o front-end manda em toda chamada à API.
 * trocarSenha = true: a senha é provisória e o front-end abre direto a tela de troca de senha
 * (até lá, a API recusa as outras chamadas).
 */
public record LoginResponse(
        Long id,
        String nome,
        Perfil perfil,
        String token,
        boolean trocarSenha) {
}
