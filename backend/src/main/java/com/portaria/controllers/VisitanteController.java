package com.portaria.controllers;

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
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import com.portaria.config.AutenticacaoInterceptor;
import com.portaria.dtos.VisitanteRequest;
import com.portaria.dtos.VisitanteResponse;
import com.portaria.entities.enums.Perfil;
import com.portaria.exceptions.ForbiddenException;
import com.portaria.services.VisitanteService;
import com.portaria.services.SessaoService.Sessao;

@RestController
@RequestMapping("/api/visitantes")
public class VisitanteController {

    @Autowired
    private VisitanteService service;

    // Sem parâmetro, os ativos; com ?desativados=true, os cadastros desativados (guardados no banco)
    @GetMapping
    public ResponseEntity<List<VisitanteResponse>> getAll(
            @RequestParam(name = "desativados", defaultValue = "false") boolean desativados) {
        return ResponseEntity.ok(service.getVisitantes(desativados));
    }

    @GetMapping("{id}")
    public ResponseEntity<VisitanteResponse> getById(@PathVariable("id") long id) {
        return ResponseEntity.ok(service.getVisitanteById(id));
    }

    @PostMapping
    public ResponseEntity<VisitanteResponse> save(@Validated @RequestBody VisitanteRequest request) {
        VisitanteResponse visitante = service.save(request);
        URI location = ServletUriComponentsBuilder
                .fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(visitante.id())
                .toUri();
        return ResponseEntity.created(location).body(visitante);
    }

    @PutMapping("{id}")
    public ResponseEntity<Void> update(@PathVariable("id") long id, @Validated @RequestBody VisitanteRequest request) {
        service.update(id, request);
        return ResponseEntity.noContent().build();
    }

    // O cadastro nunca é apagado: o DELETE só desativa, e só o administrador pode fazer isso
    @DeleteMapping("{id}")
    public ResponseEntity<Void> delete(@PathVariable("id") long id,
            @RequestAttribute(AutenticacaoInterceptor.SESSAO) Sessao sessao) {
        if (sessao.perfil() != Perfil.ADMINISTRADOR) {
            throw new ForbiddenException("Apenas o administrador pode desativar um visitante.");
        }
        service.desativar(id);
        return ResponseEntity.noContent().build();
    }

    // Só o administrador traz de volta um cadastro desativado
    @PutMapping("{id}/reativar")
    public ResponseEntity<Void> reativar(@PathVariable("id") long id,
            @RequestAttribute(AutenticacaoInterceptor.SESSAO) Sessao sessao) {
        if (sessao.perfil() != Perfil.ADMINISTRADOR) {
            throw new ForbiddenException("Apenas o administrador pode reativar um visitante desativado.");
        }
        service.reativar(id);
        return ResponseEntity.noContent().build();
    }
}
