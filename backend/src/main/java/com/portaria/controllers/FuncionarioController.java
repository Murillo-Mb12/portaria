package com.portaria.controllers;

import org.springframework.web.bind.annotation.RequestAttribute;
import com.portaria.config.AutenticacaoInterceptor;
import com.portaria.services.SessaoService.Sessao;

import java.net.URI;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import com.portaria.dtos.FuncionarioRequest;
import com.portaria.dtos.FuncionarioResponse;
import com.portaria.services.FuncionarioService;

@RestController
@RequestMapping("/api/funcionarios")
public class FuncionarioController {

    @Autowired
    private FuncionarioService service;

    // Sem parâmetro, os ativos; com ?desativados=true, os que não entram mais no sistema
    @GetMapping
    public ResponseEntity<List<FuncionarioResponse>> getAll(
            @RequestParam(name = "desativados", defaultValue = "false") boolean desativados) {
        return ResponseEntity.ok(service.getFuncionarios(desativados));
    }

    @GetMapping("{id}")
    public ResponseEntity<FuncionarioResponse> getById(@PathVariable("id") long id) {
        return ResponseEntity.ok(service.getFuncionarioById(id));
    }

    @PostMapping
    public ResponseEntity<FuncionarioResponse> save(@Validated @RequestBody FuncionarioRequest request) {
        FuncionarioResponse funcionario = service.save(request);
        URI location = ServletUriComponentsBuilder
                .fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(funcionario.id())
                .toUri();
        return ResponseEntity.created(location).body(funcionario);
    }

    @PutMapping("{id}")
    public ResponseEntity<Void> update(@PathVariable("id") long id, @Validated @RequestBody FuncionarioRequest request,
            @RequestAttribute(AutenticacaoInterceptor.SESSAO) Sessao sessao) {
        service.update(id, request, sessao.funcionarioId());
        return ResponseEntity.noContent().build();
    }

    // O funcionário nunca é apagado: o DELETE desativa o cadastro (a rota inteira já é só do administrador)
    @DeleteMapping("{id}")
    public ResponseEntity<Void> delete(@PathVariable("id") long id,
            @RequestAttribute(AutenticacaoInterceptor.SESSAO) Sessao sessao) {
        service.desativar(id, sessao.funcionarioId());
        return ResponseEntity.noContent().build();
    }

    @PutMapping("{id}/reativar")
    public ResponseEntity<Void> reativar(@PathVariable("id") long id) {
        service.reativar(id);
        return ResponseEntity.noContent().build();
    }
}
