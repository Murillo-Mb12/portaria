package com.portaria.dtos;

/** Versão curta do visitante, usada na lista de pessoas de um veículo. */
public record PessoaResumo(
        Long id,
        String nome,
        boolean desativado) {
}
