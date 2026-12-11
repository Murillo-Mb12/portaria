package com.portaria.services;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.portaria.dtos.VeiculoRequest;
import com.portaria.dtos.VeiculoResponse;
import com.portaria.entities.Veiculo;
import com.portaria.entities.Visitante;
import com.portaria.entities.enums.TipoVeiculo;
import com.portaria.exceptions.BadRequestException;
import com.portaria.exceptions.BusinessException;
import com.portaria.exceptions.ResourceNotFoundException;
import com.portaria.mappers.VeiculoMapper;
import com.portaria.repositories.AcessoRepository;
import com.portaria.repositories.VeiculoRepository;

@Service
@Transactional
public class VeiculoService {

    @Autowired
    private VeiculoRepository repository;

    @Autowired
    private AcessoRepository acessoRepository;

    @Autowired
    private VisitanteService visitanteService;

    /** Sem filtro, só os ativos (uso diário). Com desativados = true, só os cadastros desativados. */
    @Transactional(readOnly = true)
    public List<VeiculoResponse> getVeiculos(boolean desativados) {
        List<Veiculo> lista = desativados
                ? repository.findByDesativadoEmIsNotNullOrderByPlacaAsc()
                : repository.findByDesativadoEmIsNullOrderByPlacaAsc();
        return lista.stream()
                .map(VeiculoMapper::toDTO)
                .toList();
    }

    @Transactional(readOnly = true)
    public VeiculoResponse getVeiculoById(long id) {
        return VeiculoMapper.toDTO(findEntity(id));
    }

    public VeiculoResponse save(VeiculoRequest request) {
        String placa = VeiculoMapper.normalizarPlaca(request.placa());
        repository.findByPlaca(placa).ifPresent(existente -> {
            if (existente.isDesativado()) {
                throw new BusinessException("Já existe um veículo com a placa " + placa + ", desativado em "
                        + existente.getDesativadoEm().format(MoradorService.DATA) + ". O administrador pode reativá-lo na lista de desativados.");
            }
            throw new BusinessException("Já existe um veículo com a placa " + placa);
        });
        Veiculo veiculo = new Veiculo();
        preencher(veiculo, request, placa);
        return VeiculoMapper.toDTO(repository.save(veiculo));
    }

    public void update(long id, VeiculoRequest request) {
        Veiculo aux = findEntity(id);
        String placa = VeiculoMapper.normalizarPlaca(request.placa());
        if (repository.existsByPlacaAndIdNot(placa, id)) {
            throw new BusinessException("Já existe um veículo com a placa " + placa);
        }
        preencher(aux, request, placa);
        repository.save(aux);
    }

    /**
     * O veículo nunca é apagado do banco. Quando deixa de ser usado, o cadastro é desativado:
     * some das telas de uso diário, mas continua guardado com todo o histórico de acessos.
     */
    public void desativar(long id) {
        Veiculo veiculo = findEntity(id);
        if (veiculo.isDesativado()) {
            throw new BusinessException("O veículo " + veiculo.getPlaca() + " já está desativado.");
        }
        if (acessoRepository.existsByVeiculoIdAndSaidaIsNull(id)) {
            throw new BusinessException("O veículo " + veiculo.getPlaca()
                    + " consta como presente. Registre a saída antes de desativar o cadastro.");
        }
        veiculo.setDesativadoEm(LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS));
        repository.save(veiculo);
    }

    /** Desfaz a desativação (voltou a ser usado ou foi desativado por engano). */
    public void reativar(long id) {
        Veiculo veiculo = findEntity(id);
        if (!veiculo.isDesativado()) {
            throw new BusinessException("O veículo " + veiculo.getPlaca() + " já está ativo.");
        }
        veiculo.setDesativadoEm(null);
        repository.save(veiculo);
    }

    Veiculo findEntity(long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Veículo não encontrado"));
    }

    /**
     * Regra do tipo:
     *  VISITANTE          -> precisa de uma ou mais pessoas vinculadas (ex.: família)
     *  INSTITUICAO/OUTRO  -> precisa do nome do responsável
     */
    private void preencher(Veiculo veiculo, VeiculoRequest request, String placa) {
        veiculo.setPlaca(placa);
        veiculo.setMarca(request.marca().trim());
        veiculo.setModelo(request.modelo().trim());
        veiculo.setCor(request.cor().trim());
        veiculo.setTipo(request.tipo());
        // Visitante desativado não entra em veículo novo; um vínculo que já existia continua guardado
        Set<Long> vinculosAtuais = new LinkedHashSet<>();
        veiculo.getPessoas().forEach(p -> vinculosAtuais.add(p.getId()));
        veiculo.getPessoas().clear();

        if (request.tipo() == TipoVeiculo.VISITANTE) {
            if (request.pessoaIds() == null || request.pessoaIds().isEmpty()) {
                throw new BadRequestException("Vincule pelo menos uma pessoa ao veículo.");
            }
            Set<Visitante> pessoas = new LinkedHashSet<>();
            for (Long pessoaId : request.pessoaIds()) {
                Visitante pessoa = visitanteService.findEntity(pessoaId);
                if (pessoa.isDesativado() && !vinculosAtuais.contains(pessoaId)) {
                    throw new BusinessException("O cadastro de " + pessoa.getNome() + " está desativado e não pode ser vinculado ao veículo.");
                }
                pessoas.add(pessoa);
            }
            veiculo.getPessoas().addAll(pessoas);
            veiculo.setResponsavel(null);
        } else {
            if (request.responsavel() == null || request.responsavel().isBlank()) {
                throw new BadRequestException("Informe o responsável pelo veículo.");
            }
            veiculo.setResponsavel(request.responsavel().trim());
        }
    }
}
