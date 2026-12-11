package com.portaria.entities;

import java.time.LocalDateTime;

import com.portaria.entities.enums.Perfil;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "TBL_FUNCIONARIO")
public class Funcionario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String nome;

    @Column(nullable = false, unique = true, length = 50)
    private String usuario;

    // Hash BCrypt da senha (nunca o texto puro). Ver PasswordConfig e FuncionarioService.
    @Column(nullable = false, length = 100)
    private String senha;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Perfil perfil;

    // Senha provisória (definida pelo administrador ou na instalação): precisa ser trocada no próximo login
    @Column(name = "TROCAR_SENHA", nullable = false)
    private boolean trocarSenha;

    // O cadastro nunca é apagado: desativado, fica no banco para levantamentos futuros.
    @Column(name = "DESATIVADO_EM")
    private LocalDateTime desativadoEm;

    public Funcionario() {
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getNome() { return nome; }
    public void setNome(String nome) { this.nome = nome; }

    public String getUsuario() { return usuario; }
    public void setUsuario(String usuario) { this.usuario = usuario; }

    public String getSenha() { return senha; }
    public void setSenha(String senha) { this.senha = senha; }

    public Perfil getPerfil() { return perfil; }
    public void setPerfil(Perfil perfil) { this.perfil = perfil; }

    public boolean isTrocarSenha() { return trocarSenha; }
    public void setTrocarSenha(boolean trocarSenha) { this.trocarSenha = trocarSenha; }

    public LocalDateTime getDesativadoEm() { return desativadoEm; }
    public void setDesativadoEm(LocalDateTime desativadoEm) { this.desativadoEm = desativadoEm; }

    public boolean isDesativado() { return desativadoEm != null; }
}
