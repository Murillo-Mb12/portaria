package com.portaria.services;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.portaria.dtos.MoradorRequest;
import com.portaria.dtos.MoradorResponse;
import com.portaria.entities.Morador;
import com.portaria.exceptions.BusinessException;
import com.portaria.exceptions.ResourceNotFoundException;
import com.portaria.mappers.MoradorMapper;
import com.portaria.repositories.AcessoRepository;
import com.portaria.repositories.MoradorRepository;

@Service
@Transactional
public class MoradorService {

    static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    @Autowired
    private MoradorRepository repository;

    @Autowired
    private AcessoRepository acessoRepository;

    /** Sem filtro, só os ativos (uso diário). Com desligados = true, só os que já deixaram o Lar. */
    @Transactional(readOnly = true)
    public List<MoradorResponse> getMoradores(boolean desligados) {
        List<Morador> lista = desligados
                ? repository.findByDesligadoEmIsNotNullOrderByNomeAsc()
                : repository.findByDesligadoEmIsNullOrderByNomeAsc();
        return lista.stream().map(MoradorMapper::toDTO).toList();
    }

    @Transactional(readOnly = true)
    public MoradorResponse getMoradorById(long id) {
        return MoradorMapper.toDTO(findEntity(id));
    }

    public MoradorResponse save(MoradorRequest request) {
        String cpf = request.cpf().trim();
        repository.findByCpf(cpf).ifPresent(existente -> {
            if (existente.isDesligado()) {
                throw new BusinessException("Já existe um morador com o CPF " + cpf + ", desligado em "
                        + existente.getDesligadoEm().format(DATA) + ". Em caso de retorno ao Lar, o administrador pode reativá-lo na lista de desligados.");
            }
            throw new BusinessException("Já existe um morador com o CPF " + cpf);
        });
        Morador morador = repository.save(MoradorMapper.toEntity(request));
        return MoradorMapper.toDTO(morador);
    }

    public void update(long id, MoradorRequest request) {
        Morador aux = findEntity(id);
        if (repository.existsByCpfAndIdNot(request.cpf().trim(), id)) {
            throw new BusinessException("Já existe um morador com o CPF " + request.cpf().trim());
        }
        aux.setNome(request.nome().trim());
        aux.setUnidade(request.unidade().trim());
        aux.setCpf(request.cpf().trim());
        repository.save(aux);
    }

    /**
     * O morador nunca é apagado do banco. Quando deixa o Lar, o cadastro é desligado:
     * some das telas de uso diário, mas continua guardado com todo o histórico de visitas.
     */
    public void desligar(long id) {
        Morador morador = findEntity(id);
        if (morador.isDesligado()) {
            throw new BusinessException("O cadastro de " + morador.getNome() + " já está desligado.");
        }
        if (acessoRepository.existsByMoradorIdAndSaidaIsNull(id)) {
            throw new BusinessException("Há uma visita em andamento para " + morador.getNome()
                    + ". Registre a saída do visitante antes de desligar o cadastro.");
        }
        morador.setDesligadoEm(LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS));
        repository.save(morador);
    }

    /** Desfaz o desligamento (volta ao Lar ou desligado por engano). */
    public void reativar(long id) {
        Morador morador = findEntity(id);
        if (!morador.isDesligado()) {
            throw new BusinessException("O cadastro de " + morador.getNome() + " já está ativo.");
        }
        morador.setDesligadoEm(null);
        repository.save(morador);
    }

    // Usado também pelo VisitanteService e pelo AcessoService
    Morador findEntity(long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Morador não encontrado"));
    }
}
