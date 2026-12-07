package com.portaria.config;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.sql.Connection;
import java.sql.DatabaseMetaData;

import javax.sql.DataSource;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import com.portaria.entities.Funcionario;
import com.portaria.entities.enums.Perfil;
import com.portaria.repositories.FuncionarioRepository;

/** Conferências de quando o sistema liga: banco exigido e administrador da instalação nova. */
class VerificacoesDeInicioTests {

    private final FuncionarioRepository funcionarios = mock(FuncionarioRepository.class);
    private final BCryptPasswordEncoder bcrypt = new BCryptPasswordEncoder();

    private DataSource banco(String nome) throws Exception {
        DataSource ds = mock(DataSource.class);
        Connection conexao = mock(Connection.class);
        DatabaseMetaData meta = mock(DatabaseMetaData.class);
        when(ds.getConnection()).thenReturn(conexao);
        when(conexao.getMetaData()).thenReturn(meta);
        when(meta.getDatabaseProductName()).thenReturn(nome);
        return ds;
    }

    private VerificacoesDeInicio verificacoes(String banco, boolean exigirPostgresql, String senha) throws Exception {
        return new VerificacoesDeInicio(banco(banco), funcionarios, bcrypt, exigirPostgresql, "admin", senha);
    }

    @Test
    void instalacaoDoLarNaoLigaComOH2() throws Exception {
        when(funcionarios.count()).thenReturn(1L);
        assertThrows(IllegalStateException.class, () -> verificacoes("H2", true, "").run(null));
        verificacoes("PostgreSQL", true, "").run(null); // com o PostgreSQL liga normalmente
    }

    @Test
    void instalacaoNovaSemSenhaInicialNaoLiga() throws Exception {
        when(funcionarios.count()).thenReturn(0L);
        assertThrows(IllegalStateException.class, () -> verificacoes("PostgreSQL", true, "").run(null));
        assertThrows(IllegalStateException.class, () -> verificacoes("PostgreSQL", true, "1234").run(null));
        verify(funcionarios, never()).save(any());
    }

    @Test
    void instalacaoNovaCriaOAdministradorComSenhaProvisoria() throws Exception {
        when(funcionarios.count()).thenReturn(0L);
        verificacoes("PostgreSQL", true, "Inicial2026").run(null);

        ArgumentCaptor<Funcionario> salvo = ArgumentCaptor.forClass(Funcionario.class);
        verify(funcionarios).save(salvo.capture());
        Funcionario admin = salvo.getValue();
        assertTrue(admin.getPerfil() == Perfil.ADMINISTRADOR && admin.isTrocarSenha());
        // No banco fica só o hash BCrypt, nunca a senha
        assertFalse(admin.getSenha().contains("Inicial2026"));
        assertTrue(bcrypt.matches("Inicial2026", admin.getSenha()));
    }

    @Test
    void comFuncionariosCadastradosNaoCriaNinguem() throws Exception {
        when(funcionarios.count()).thenReturn(3L);
        verificacoes("PostgreSQL", true, "Inicial2026").run(null);
        verify(funcionarios, never()).save(any());
    }
}
