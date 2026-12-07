package com.portaria.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;

import com.portaria.entities.enums.Perfil;
import com.portaria.services.SessaoService.Motivo;

/**
 * Regras de tempo da sessão no computador compartilhado da portaria (12 h no máximo, 30 min sem uso),
 * com um relógio controlado pelo teste.
 */
class SessaoServiceTests {

    /** Relógio que só anda quando o teste manda. */
    static class RelogioDeTeste extends Clock {
        private Instant agora = Instant.parse("2026-11-20T07:00:00Z");

        void avancar(Duration tempo) { agora = agora.plus(tempo); }

        @Override public Instant instant() { return agora; }
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
    }

    private final RelogioDeTeste relogio = new RelogioDeTeste();
    private final SessaoService sessoes = new SessaoService(12, 30, relogio);

    private String abrir() {
        return sessoes.abrir(2L, "Carlos Porteiro", Perfil.PORTEIRO, false);
    }

    @Test
    void trintaMinutosSemUsoEncerramASessao() {
        String token = abrir();
        relogio.avancar(Duration.ofMinutes(29));
        assertTrue(sessoes.conferir(token, true).valida());

        relogio.avancar(Duration.ofMinutes(31));
        assertEquals(Motivo.INATIVIDADE, sessoes.conferir(token, true).motivo());
        // Depois de encerrada, o token não volta a valer
        assertTrue(sessoes.validar(token).isEmpty());
    }

    @Test
    void atualizacaoAutomaticaDaTelaNaoContaComoUso() {
        String token = abrir();
        // A tela de Entrada e saída se atualiza sozinha a cada 30 s durante 40 minutos
        for (int i = 0; i < 59; i++) {
            relogio.avancar(Duration.ofSeconds(30));
            assertTrue(sessoes.conferir(token, false).valida());
        }
        relogio.avancar(Duration.ofMinutes(11));
        assertEquals(Motivo.INATIVIDADE, sessoes.conferir(token, false).motivo());
    }

    @Test
    void usoDoSistemaRenovaAContagemDeInatividade() {
        String token = abrir();
        relogio.avancar(Duration.ofMinutes(20));
        assertTrue(sessoes.conferir(token, true).valida());
        relogio.avancar(Duration.ofMinutes(25));
        assertTrue(sessoes.conferir(token, true).valida());
    }

    @Test
    void mesmoEmUsoASessaoTerminaDozeHorasDepoisDoLogin() {
        String token = abrir();
        for (int i = 0; i < 36; i++) {
            relogio.avancar(Duration.ofMinutes(20));
            assertTrue(sessoes.conferir(token, true).valida());
        }
        relogio.avancar(Duration.ofMinutes(1));
        assertEquals(Motivo.DURACAO, sessoes.conferir(token, true).motivo());
    }
}
