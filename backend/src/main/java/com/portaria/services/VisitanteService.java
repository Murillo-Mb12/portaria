package com.portaria.services;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.portaria.dtos.VisitanteRequest;
import com.portaria.dtos.VisitanteResponse;
import com.portaria.entities.Morador;
import com.portaria.entities.Visitante;
import com.portaria.exceptions.BusinessException;
import com.portaria.exceptions.ResourceNotFoundException;
import com.portaria.mappers.VisitanteMapper;
import com.portaria.repositories.AcessoRepository;
import com.portaria.repositories.VisitanteRepository;

@Service
@Transactional
public class VisitanteService {

    @Autowired
    private VisitanteRepository repository;

    @Autowired
    private MoradorService moradorService;

    @Autowired
    private AcessoRepository acessoRepository;

    /** Sem filtro, só os ativos (uso diário). Com desativados = true, só os cadastros desativados. */
    @Transactional(readOnly = true)
    public List<VisitanteResponse> getVisitantes(boolean desativados) {
        List<Visitante> lista = desativados
                ? repository.findByDesativadoEmIsNotNullOrderByNomeAsc()
                : repository.findByDesativadoEmIsNullOrderByNomeAsc();
        return lista.stream()
                .map(VisitanteMapper::toDTO)
                .toList();
    }

    @Transactional(readOnly = true)
    public VisitanteResponse getVisitanteById(long id) {
        return VisitanteMapper.toDTO(findEntity(id));
    }

    public VisitanteResponse save(VisitanteRequest request) {
        String cpf = request.documento().trim();
        repository.findByDocumento(cpf).ifPresent(existente -> {
            if (existente.isDesativado()) {
                throw new BusinessException("Já existe um visitante com o CPF " + cpf + ", desativado em "
                        + existente.getDesativadoEm().format(MoradorService.DATA) + ". O administrador pode reativá-lo na lista de desativados.");
            }
            throw new BusinessException("Já existe um visitante com o CPF " + cpf);
        });
        Visitante visitante = VisitanteMapper.toEntity(request, buscarMoradores(request.moradorIds(), Set.of()));
        return VisitanteMapper.toDTO(repository.save(visitante));
    }

    public void update(long id, VisitanteRequest request) {
        Visitante aux = findEntity(id);
        if (repository.existsByDocumentoAndIdNot(request.documento().trim(), id)) {
            throw new BusinessException("Já existe um visitante com o CPF " + request.documento().trim());
        }
        aux.setNome(request.nome().trim());
        aux.setDocumento(request.documento().trim());
        aux.setTelefone(request.telefone().trim());
        aux.setVinculo(request.vinculo());
        Set<Morador> moradores = buscarMoradores(request.moradorIds(), aux.getMoradores());
        aux.getMoradores().clear();
        aux.getMoradores().addAll(moradores);
        repository.save(aux);
    }

    /**
     * O visitante nunca é apagado do banco. Quando deixa de frequentar o Lar, o cadastro é desativado:
     * some das telas de uso diário, mas continua guardado com todo o histórico de acessos.
     */
    public void desativar(long id) {
        Visitante visitante = findEntity(id);
        if (visitante.isDesativado()) {
            throw new BusinessException("O cadastro de " + visitante.getNome() + " já está desativado.");
        }
        if (acessoRepository.existsByVisitanteIdAndSaidaIsNull(id)) {
            throw new BusinessException(visitante.getNome()
                    + " está entre as pessoas presentes. Registre a saída antes de desativar o cadastro.");
        }
        visitante.setDesativadoEm(LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS));
        repository.save(visitante);
    }

    /** Desfaz a desativação (voltou a visitar ou foi desativado por engano). */
    public void reativar(long id) {
        Visitante visitante = findEntity(id);
        if (!visitante.isDesativado()) {
            throw new BusinessException("O cadastro de " + visitante.getNome() + " já está ativo.");
        }
        visitante.setDesativadoEm(null);
        repository.save(visitante);
    }

    Visitante findEntity(long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Visitante não encontrado"));
    }

    /** Morador desligado não recebe visitante novo; um vínculo que já existia continua guardado. */
    private Set<Morador> buscarMoradores(List<Long> ids, Set<Morador> vinculosAtuais) {
        Set<Morador> moradores = new LinkedHashSet<>();
        for (Long moradorId : ids) {
            Morador morador = moradorService.findEntity(moradorId);
            boolean jaVinculado = vinculosAtuais.stream().anyMatch(m -> m.getId().equals(moradorId));
            if (morador.isDesligado() && !jaVinculado) {
                throw new BusinessException("O cadastro de " + morador.getNome() + " está desligado e não pode receber novos visitantes.");
            }
            moradores.add(morador);
        }
        return moradores;
    }
}
