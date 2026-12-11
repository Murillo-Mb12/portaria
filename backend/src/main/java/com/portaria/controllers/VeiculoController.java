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
import com.portaria.dtos.VeiculoRequest;
import com.portaria.dtos.VeiculoResponse;
import com.portaria.entities.enums.Perfil;
import com.portaria.exceptions.ForbiddenException;
import com.portaria.services.VeiculoService;
import com.portaria.services.SessaoService.Sessao;

@RestController
@RequestMapping("/api/veiculos")
public class VeiculoController {

    @Autowired
    private VeiculoService service;

    // Sem parâmetro, os ativos; com ?desativados=true, os cadastros desativados (guardados no banco)
    @GetMapping
    public ResponseEntity<List<VeiculoResponse>> getAll(
            @RequestParam(name = "desativados", defaultValue = "false") boolean desativados) {
        return ResponseEntity.ok(service.getVeiculos(desativados));
    }

    @GetMapping("{id}")
    public ResponseEntity<VeiculoResponse> getById(@PathVariable("id") long id) {
        return ResponseEntity.ok(service.getVeiculoById(id));
    }

    @PostMapping
    public ResponseEntity<VeiculoResponse> save(@Validated @RequestBody VeiculoRequest request) {
        VeiculoResponse veiculo = service.save(request);
        URI location = ServletUriComponentsBuilder
                .fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(veiculo.id())
                .toUri();
        return ResponseEntity.created(location).body(veiculo);
    }

    @PutMapping("{id}")
    public ResponseEntity<Void> update(@PathVariable("id") long id, @Validated @RequestBody VeiculoRequest request) {
        service.update(id, request);
        return ResponseEntity.noContent().build();
    }

    // O cadastro nunca é apagado: o DELETE só desativa, e só o administrador pode fazer isso
    @DeleteMapping("{id}")
    public ResponseEntity<Void> delete(@PathVariable("id") long id,
            @RequestAttribute(AutenticacaoInterceptor.SESSAO) Sessao sessao) {
        if (sessao.perfil() != Perfil.ADMINISTRADOR) {
            throw new ForbiddenException("Apenas o administrador pode desativar um veículo.");
        }
        service.desativar(id);
        return ResponseEntity.noContent().build();
    }

    // Só o administrador traz de volta um cadastro desativado
    @PutMapping("{id}/reativar")
    public ResponseEntity<Void> reativar(@PathVariable("id") long id,
            @RequestAttribute(AutenticacaoInterceptor.SESSAO) Sessao sessao) {
        if (sessao.perfil() != Perfil.ADMINISTRADOR) {
            throw new ForbiddenException("Apenas o administrador pode reativar um veículo desativado.");
        }
        service.reativar(id);
        return ResponseEntity.noContent().build();
    }
}
