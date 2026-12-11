package com.portaria.entities;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "TBL_MORADOR")
public class Morador {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String nome;

    @Column(nullable = false, length = 50)
    private String unidade;

    @Column(unique = true, length = 14)
    private String cpf;

    // Quando o morador deixou o Lar. Vazio = morador ativo.
    // O cadastro nunca é apagado: fica no banco para levantamentos futuros.
    @Column(name = "DESLIGADO_EM")
    private LocalDateTime desligadoEm;

    public Morador() {
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getNome() { return nome; }
    public void setNome(String nome) { this.nome = nome; }

    public String getUnidade() { return unidade; }
    public void setUnidade(String unidade) { this.unidade = unidade; }

    public String getCpf() { return cpf; }
    public void setCpf(String cpf) { this.cpf = cpf; }

    public LocalDateTime getDesligadoEm() { return desligadoEm; }
    public void setDesligadoEm(LocalDateTime desligadoEm) { this.desligadoEm = desligadoEm; }

    public boolean isDesligado() { return desligadoEm != null; }
}
