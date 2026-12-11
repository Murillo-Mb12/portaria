package com.portaria.services;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.portaria.dtos.FuncionarioRequest;
import com.portaria.dtos.FuncionarioResponse;
import com.portaria.dtos.LoginRequest;
import com.portaria.dtos.LoginResponse;
import com.portaria.dtos.TrocaSenhaRequest;
import com.portaria.entities.Funcionario;
import com.portaria.entities.enums.Perfil;
import com.portaria.exceptions.BadRequestException;
import com.portaria.exceptions.BusinessException;
import com.portaria.exceptions.ResourceNotFoundException;
import com.portaria.exceptions.UnauthorizedException;
import com.portaria.mappers.FuncionarioMapper;
import com.portaria.repositories.FuncionarioRepository;

@Service
@Transactional
public class FuncionarioService {

    /** Registro dos eventos de segurança (logins, senhas erradas, bloqueios). Nunca registra senhas. */
    private static final Logger seguranca = LoggerFactory.getLogger("SEGURANCA");

    @Autowired
    private FuncionarioRepository repository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private SessaoService sessaoService;

    @Autowired
    private TentativasLoginService tentativas;

    /** Hash de uma senha qualquer: usado quando o usuário não existe, para a resposta demorar o mesmo tanto. */
    private String hashFalso;

    /**
     * RF01 - Login: compara a senha digitada com o hash BCrypt salvo no banco.
     * Senhas erradas seguidas bloqueiam o usuário/aparelho por um tempo (TentativasLoginService).
     * A mensagem de erro é a mesma para usuário inexistente e senha errada, e o tempo de resposta também,
     * para ninguém descobrir quais usuários existem.
     */
    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request, String ip) {
        String usuario = request.usuario().trim();
        tentativas.verificar(usuario, ip);

        Funcionario funcionario = repository.findByUsuario(usuario).orElse(null);
        String hash = funcionario != null ? funcionario.getSenha() : hashFalso();
        boolean senhaCerta = passwordEncoder.matches(request.senha(), hash) && funcionario != null;

        if (!senhaCerta) {
            boolean bloqueou = tentativas.registrarFalha(usuario, ip);
            seguranca.warn("Login recusado: usuario='{}' ip={}{}", paraLog(usuario), ip, bloqueou ? " -> BLOQUEADO por 15 min" : "");
            throw new UnauthorizedException("Usuário ou senha inválidos.");
        }
        // Funcionário desativado não entra mais (o cadastro só fica guardado)
        if (funcionario.isDesativado()) {
            seguranca.warn("Login recusado (usuário desativado): usuario='{}' ip={}", paraLog(usuario), ip);
            throw new UnauthorizedException("Este usuário foi desativado. Fale com o administrador.");
        }
        tentativas.registrarSucesso(usuario, ip);
        seguranca.info("Login: usuario='{}' perfil={} ip={}", paraLog(usuario), funcionario.getPerfil(), ip);
        String token = sessaoService.abrir(funcionario.getId(), funcionario.getNome(), funcionario.getPerfil(),
                funcionario.isTrocarSenha());
        return FuncionarioMapper.toLoginDTO(funcionario, token);
    }

    /**
     * Troca da própria senha. Confere a senha atual, grava a nova (hash BCrypt), tira a marca de
     * senha provisória e encerra as outras sessões da pessoa. Devolve uma sessão nova.
     */
    public LoginResponse trocarSenha(Long funcionarioId, TrocaSenhaRequest request, String ip) {
        Funcionario funcionario = findEntity(funcionarioId);
        if (!passwordEncoder.matches(request.senhaAtual(), funcionario.getSenha())) {
            seguranca.warn("Troca de senha recusada (senha atual errada): usuario='{}' ip={}",
                    paraLog(funcionario.getUsuario()), ip);
            throw new BadRequestException("Senha atual incorreta.");
        }
        if (request.novaSenha().equals(request.senhaAtual())) {
            throw new BadRequestException("A nova senha precisa ser diferente da atual.");
        }
        funcionario.setSenha(passwordEncoder.encode(request.novaSenha()));
        funcionario.setTrocarSenha(false);
        repository.save(funcionario);
        sessaoService.encerrarSessoesDe(funcionarioId);
        seguranca.info("Senha trocada: usuario='{}' ip={}", paraLog(funcionario.getUsuario()), ip);
        String token = sessaoService.abrir(funcionario.getId(), funcionario.getNome(), funcionario.getPerfil(), false);
        return FuncionarioMapper.toLoginDTO(funcionario, token);
    }

    /** Tira quebras de linha do que foi digitado, para ninguém forjar linhas falsas no registro. */
    private static String paraLog(String texto) {
        return texto.replaceAll("[\r\n\t]", "_");
    }

    private String hashFalso() {
        if (hashFalso == null) hashFalso = passwordEncoder.encode("senha-que-nao-existe");
        return hashFalso;
    }

    /** Sem filtro, só os ativos. Com desativados = true, só os que não entram mais no sistema. */
    @Transactional(readOnly = true)
    public List<FuncionarioResponse> getFuncionarios(boolean desativados) {
        List<Funcionario> lista = desativados
                ? repository.findByDesativadoEmIsNotNullOrderByNomeAsc()
                : repository.findByDesativadoEmIsNullOrderByNomeAsc();
        return lista.stream()
                .map(FuncionarioMapper::toDTO)
                .toList();
    }

    @Transactional(readOnly = true)
    public FuncionarioResponse getFuncionarioById(long id) {
        return FuncionarioMapper.toDTO(findEntity(id));
    }

    public FuncionarioResponse save(FuncionarioRequest request) {
        if (!temSenha(request)) {
            throw new BadRequestException("Informe a senha do novo funcionário.");
        }
        String usuario = request.usuario().trim();
        repository.findByUsuario(usuario).ifPresent(existente -> {
            if (existente.isDesativado()) {
                throw new BusinessException("O usuário '" + usuario + "' pertence a " + existente.getNome()
                        + ", desativado em " + existente.getDesativadoEm().format(MoradorService.DATA)
                        + ". Reative o cadastro na lista de desativados ou escolha outro nome de usuário.");
            }
            throw new BusinessException("O usuário '" + usuario + "' já está em uso.");
        });
        Funcionario funcionario = FuncionarioMapper.toEntity(request, passwordEncoder.encode(request.senha()));
        return FuncionarioMapper.toDTO(repository.save(funcionario));
    }

    /** quemEdita = id do administrador logado (se ele mudar a própria senha aqui, ela não fica provisória). */
    public void update(long id, FuncionarioRequest request, Long quemEdita) {
        Funcionario aux = findEntity(id);
        if (repository.existsByUsuarioAndIdNot(request.usuario().trim(), id)) {
            throw new BusinessException("O usuário '" + request.usuario().trim() + "' já está em uso.");
        }
        if (!aux.isDesativado() && aux.getPerfil() == Perfil.ADMINISTRADOR && request.perfil() != Perfil.ADMINISTRADOR
                && ultimoAdministrador()) {
            throw new BusinessException("Este é o único administrador. Cadastre outro antes de mudar o perfil dele.");
        }
        boolean mudouPerfil = aux.getPerfil() != request.perfil();
        aux.setNome(request.nome().trim());
        aux.setUsuario(request.usuario().trim());
        // Senha em branco na edição = manter a senha atual
        if (temSenha(request)) {
            aux.setSenha(passwordEncoder.encode(request.senha()));
            // Senha redefinida pelo administrador é provisória: a pessoa troca no próximo login
            aux.setTrocarSenha(!Long.valueOf(id).equals(quemEdita));
        }
        aux.setPerfil(request.perfil());
        repository.save(aux);
        // Perfil ou senha mudou: quem estava logado com este usuário precisa entrar de novo
        if (temSenha(request) || mudouPerfil) {
            sessaoService.encerrarSessoesDe(id);
        }
    }

    /**
     * O funcionário nunca é apagado do banco. Quando deixa o Lar, o cadastro é desativado:
     * ele não entra mais no sistema, mas o nome continua nos acessos que registrou.
     * quemDesativa = id do administrador logado (ninguém desativa o próprio cadastro).
     */
    public void desativar(long id, Long quemDesativa) {
        Funcionario funcionario = findEntity(id);
        if (funcionario.isDesativado()) {
            throw new BusinessException("O cadastro de " + funcionario.getNome() + " já está desativado.");
        }
        if (Long.valueOf(id).equals(quemDesativa)) {
            throw new BusinessException("Você não pode desativar o seu próprio cadastro.");
        }
        if (funcionario.getPerfil() == Perfil.ADMINISTRADOR && ultimoAdministrador()) {
            throw new BusinessException("Não é possível desativar o único administrador do sistema.");
        }
        funcionario.setDesativadoEm(LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS));
        repository.save(funcionario);
        // Quem estava logado com este usuário sai na hora
        sessaoService.encerrarSessoesDe(id);
    }

    /** Desfaz a desativação (voltou a trabalhar no Lar ou foi desativado por engano). */
    public void reativar(long id) {
        Funcionario funcionario = findEntity(id);
        if (!funcionario.isDesativado()) {
            throw new BusinessException("O cadastro de " + funcionario.getNome() + " já está ativo.");
        }
        funcionario.setDesativadoEm(null);
        repository.save(funcionario);
    }

    private Funcionario findEntity(long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Funcionário não encontrado"));
    }

    // Sem administrador ativo ninguém mais conseguiria cadastrar funcionários
    private boolean ultimoAdministrador() {
        return repository.countByPerfilAndDesativadoEmIsNull(Perfil.ADMINISTRADOR) <= 1;
    }

    private static boolean temSenha(FuncionarioRequest request) {
        return request.senha() != null && !request.senha().isBlank();
    }
}
