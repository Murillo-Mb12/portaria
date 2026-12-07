package com.portaria.config;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.regex.Pattern;

import javax.sql.DataSource;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import com.portaria.dtos.ValidationPatterns;
import com.portaria.entities.Funcionario;
import com.portaria.entities.enums.Perfil;
import com.portaria.repositories.FuncionarioRepository;

/**
 * Conferências feitas toda vez que o sistema liga (depois de o Flyway criar/atualizar as tabelas):
 *
 * 1. Na instalação do Lar (EXIGIR_POSTGRESQL=true no docker-compose.yml), o banco PRECISA ser o PostgreSQL.
 *    Se o perfil "postgre" não estiver ativo, o Spring usaria o H2 em memória e tudo o que fosse
 *    cadastrado sumiria ao desligar. Nesse caso o sistema se recusa a ligar, com a explicação no log.
 *
 * 2. Instalação nova (nenhum funcionário cadastrado): cria o administrador com a senha provisória
 *    do .env (ADMIN_SENHA_INICIAL) e marca a troca obrigatória no primeiro login.
 *    A senha não aparece no log, no código nem no banco (só o hash BCrypt).
 */
@Component
public class VerificacoesDeInicio implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(VerificacoesDeInicio.class);
    private static final Logger seguranca = LoggerFactory.getLogger("SEGURANCA");

    private final DataSource dataSource;
    private final FuncionarioRepository funcionarios;
    private final PasswordEncoder passwordEncoder;
    private final boolean exigirPostgresql;
    private final String usuarioAdmin;
    private final String senhaInicial;

    public VerificacoesDeInicio(DataSource dataSource, FuncionarioRepository funcionarios,
            PasswordEncoder passwordEncoder,
            @Value("${portaria.exigir-postgresql:false}") boolean exigirPostgresql,
            @Value("${portaria.admin.usuario:admin}") String usuarioAdmin,
            @Value("${portaria.admin.senha-inicial:}") String senhaInicial) {
        this.dataSource = dataSource;
        this.funcionarios = funcionarios;
        this.passwordEncoder = passwordEncoder;
        this.exigirPostgresql = exigirPostgresql;
        this.usuarioAdmin = usuarioAdmin;
        this.senhaInicial = senhaInicial;
    }

    @Override
    public void run(ApplicationArguments args) throws SQLException {
        String banco = nomeDoBanco();
        log.info("Banco de dados em uso: {}", banco);
        if (exigirPostgresql && !banco.toLowerCase().contains("postgresql")) {
            throw new IllegalStateException("Esta instalação exige o PostgreSQL, mas o sistema ligou com '" + banco
                    + "' (dados em memória, que somem ao desligar). Ative o perfil 'postgre' "
                    + "(SPRING_PROFILES_ACTIVE=postgre) e ligue de novo.");
        }
        if (funcionarios.count() == 0) {
            criarAdministradorInicial();
        }
    }

    private void criarAdministradorInicial() {
        if (senhaInicial == null || senhaInicial.isBlank()) {
            throw new IllegalStateException("Instalação nova sem nenhum funcionário: defina ADMIN_SENHA_INICIAL no "
                    + "arquivo .env (senha provisória do administrador, com 8 ou mais caracteres, letras e números) "
                    + "e ligue o sistema de novo.");
        }
        if (!Pattern.matches(ValidationPatterns.SENHA, senhaInicial)) {
            throw new IllegalStateException("ADMIN_SENHA_INICIAL precisa ter pelo menos 8 caracteres, com letras e números.");
        }
        Funcionario admin = new Funcionario();
        admin.setNome("Administrador");
        admin.setUsuario(usuarioAdmin.trim());
        admin.setSenha(passwordEncoder.encode(senhaInicial));
        admin.setPerfil(Perfil.ADMINISTRADOR);
        admin.setTrocarSenha(true);
        funcionarios.save(admin);
        seguranca.info("Instalação nova: administrador '{}' criado com senha provisória (troca obrigatória no primeiro login)",
                admin.getUsuario());
    }

    private String nomeDoBanco() throws SQLException {
        try (Connection conexao = dataSource.getConnection()) {
            return conexao.getMetaData().getDatabaseProductName();
        }
    }
}
