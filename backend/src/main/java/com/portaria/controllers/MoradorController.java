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
import com.portaria.dtos.MoradorRequest;
import com.portaria.dtos.MoradorResponse;
import com.portaria.entities.enums.Perfil;
import com.portaria.exceptions.ForbiddenException;
import com.portaria.services.MoradorService;
import com.portaria.services.SessaoService.Sessao;

@RestController
@RequestMapping("/api/moradores")
public class MoradorController {

    @Autowired
    private MoradorService service;

    @GetMapping
    // GET /api/moradores -> ativos; GET /api/moradores?desligados=true -> os que já deixaram o Lar
    public ResponseEntity<List<MoradorResponse>> getAll(@RequestParam(defaultValue = "false") boolean desligados) {
        return ResponseEntity.ok(service.getMoradores(desligados));
    }

    @GetMapping("{id}")
    public ResponseEntity<MoradorResponse> getById(@PathVariable("id") long id) {
        return ResponseEntity.ok(service.getMoradorById(id));
    }

    @PostMapping
    public ResponseEntity<MoradorResponse> save(@Validated @RequestBody MoradorRequest request) {
        MoradorResponse morador = service.save(request);
        URI location = ServletUriComponentsBuilder
                .fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(morador.id())
                .toUri();
        return ResponseEntity.created(location).body(morador);
    }

    @PutMapping("{id}")
    public ResponseEntity<Void> update(@PathVariable("id") long id, @Validated @RequestBody MoradorRequest request) {
        service.update(id, request);
        return ResponseEntity.noContent().build();
    }

    // O morador nunca é apagado: o DELETE só desliga o cadastro, e só o administrador pode fazer isso
    @DeleteMapping("{id}")
    public ResponseEntity<Void> delete(@PathVariable("id") long id,
            @RequestAttribute(AutenticacaoInterceptor.SESSAO) Sessao sessao) {
        if (sessao.perfil() != Perfil.ADMINISTRADOR) {
            throw new ForbiddenException("Apenas o administrador pode desligar um morador.");
        }
        service.desligar(id);
        return ResponseEntity.noContent().build();
    }

    // Só o administrador traz de volta um morador desligado
    @PutMapping("{id}/reativar")
    public ResponseEntity<Void> reativar(@PathVariable("id") long id,
            @RequestAttribute(AutenticacaoInterceptor.SESSAO) Sessao sessao) {
        if (sessao.perfil() != Perfil.ADMINISTRADOR) {
            throw new ForbiddenException("Apenas o administrador pode reativar um morador desligado.");
        }
        service.reativar(id);
        return ResponseEntity.noContent().build();
    }
}
