package com.portaria.controllers;

import java.util.Map;

import javax.sql.DataSource;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Situação do sistema, sem login: usado pelo Docker (healthcheck) e na instalação para confirmar
 * que a tela, a API e o banco estão respondendo. Não devolve nenhum dado das pessoas.
 * http://localhost:4200/api/status -> {"status":"ok","banco":"PostgreSQL"}
 */
@RestController
@RequestMapping("/api/status")
public class StatusController {

    private final DataSource dataSource;

    public StatusController(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @GetMapping
    public ResponseEntity<Map<String, String>> status() {
        try (var conexao = dataSource.getConnection()) {
            if (!conexao.isValid(2)) throw new IllegalStateException();
            return ResponseEntity.ok(Map.of("status", "ok", "banco", conexao.getMetaData().getDatabaseProductName()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(Map.of("status", "erro", "banco", "sem resposta"));
        }
    }
}
