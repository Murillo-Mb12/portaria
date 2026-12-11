package com.portaria;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.transaction.annotation.Transactional;

import com.jayway.jsonpath.JsonPath;

/**
 * Testes das regras principais chamando a API de verdade (controller -> service -> banco).
 * Rodam no H2 (padrão) e também no PostgreSQL de verdade (perfil postgre,demonstracao: ver README).
 * Os dados vêm da migração de demonstração (V2): visitante 1 = Ana (visita a moradora 1), visitante 3 = Ricardo
 * (visita o morador 2), veículo 1 = Uno da Ana e do Marcos, funcionário 1 = admin, 2 = porteiro.
 * O @Transactional desfaz tudo ao fim de cada teste, então um teste não interfere no outro.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class PortariaApiTests {

    @Autowired
    private WebApplicationContext contexto;

    @Autowired
    private com.portaria.repositories.AcessoRepository acessos;

    /** Chamadas sem login (só o que vem do navegador antes de entrar). */
    private MockMvc semLogin;

    /** Chamadas já logado como administrador: toda requisição leva o token. */
    private MockMvc mvc;

    @BeforeEach
    void entrarComoAdministrador() throws Exception {
        semLogin = MockMvcBuilders.webAppContextSetup(contexto)
                .addFilters(contexto.getBean(com.portaria.config.CabecalhosSegurancaFilter.class)).build();
        mvc = comToken(tokenDe("admin", "admin123"));
    }

    // ---------- Login ----------

    @Test
    void loginComSenhaCertaDevolveOPerfil() throws Exception {
        postJson("/api/login", """
                { "usuario": "admin", "senha": "admin123" }""")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.perfil").value("ADMINISTRADOR"));
    }

    @Test
    void loginComSenhaErradaDevolve401() throws Exception {
        postJson("/api/login", """
                { "usuario": "admin", "senha": "errada" }""")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.erro").value("Usuário ou senha inválidos."));
    }

    // ---------- Proteção da API ----------

    @Test
    void loginDevolveUmToken() throws Exception {
        postJson("/api/login", """
                { "usuario": "porteiro", "senha": "1234" }""")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty());
    }

    @Test
    void semLoginAApiRecusaComStatus401() throws Exception {
        semLogin.perform(get("/api/moradores"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.erro").value("Sua sessão expirou. Entre novamente."));
        semLogin.perform(post("/api/acessos/entrada").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void tokenInventadoNaoEntra() throws Exception {
        comToken("token-inventado").perform(get("/api/acessos/presentes")).andExpect(status().isUnauthorized());
    }

    @Test
    void porteiroUsaAPortariaMasNaoMexeEmFuncionarios() throws Exception {
        MockMvc porteiro = comToken(tokenDe("porteiro", "1234"));
        porteiro.perform(get("/api/acessos/presentes")).andExpect(status().isOk());
        porteiro.perform(get("/api/funcionarios"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.erro").value("Apenas o administrador pode gerenciar funcionários."));
        porteiro.perform(delete("/api/funcionarios/{id}", 1)).andExpect(status().isForbidden());
    }

    @Test
    void depoisDeSairOTokenNaoValeMais() throws Exception {
        String token = tokenDe("porteiro", "1234");
        MockMvc porteiro = comToken(token);
        porteiro.perform(get("/api/moradores")).andExpect(status().isOk());
        porteiro.perform(post("/api/logout")).andExpect(status().isNoContent());
        porteiro.perform(get("/api/moradores")).andExpect(status().isUnauthorized());
    }

    @Test
    void funcionarioDesativadoPerdeASessao() throws Exception {
        int id = idDe(postJson("/api/funcionarios", """
                { "nome": "Porteiro Noturno", "usuario": "noturno", "senha": "Noturno2026", "perfil": "PORTEIRO" }""")
                .andExpect(status().isCreated()));
        MockMvc noturno = comToken(trocarSenha(tokenDe("noturno", "Noturno2026"), "Noturno2026", "MinhaSenha99"));
        noturno.perform(get("/api/moradores")).andExpect(status().isOk());

        mvc.perform(delete("/api/funcionarios/{id}", id)).andExpect(status().isNoContent());
        noturno.perform(get("/api/moradores")).andExpect(status().isUnauthorized());
    }

    // ---------- Senha provisória e primeiro acesso ----------

    @Test
    void senhaCriadaPeloAdministradorEProvisoria() throws Exception {
        postJson("/api/funcionarios", """
                { "nome": "Porteira Diurna", "usuario": "diurna", "senha": "Provisoria1", "perfil": "PORTEIRO" }""")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.senhaProvisoria").value(true));
        // Na lista de funcionários, o administrador vê quem ainda não fez o primeiro acesso
        mvc.perform(get("/api/funcionarios"))
                .andExpect(jsonPath("$[?(@.usuario == 'diurna')].senhaProvisoria", org.hamcrest.Matchers.contains(true)))
                .andExpect(jsonPath("$[?(@.usuario == 'porteiro')].senhaProvisoria", org.hamcrest.Matchers.contains(false)));
        semLogin.perform(post("/api/login").contentType(MediaType.APPLICATION_JSON).content("""
                { "usuario": "diurna", "senha": "Provisoria1" }"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.trocarSenha").value(true));

        // Com a senha provisória, nenhuma outra tela funciona
        String token = tokenDe("diurna", "Provisoria1");
        MockMvc diurna = comToken(token);
        diurna.perform(get("/api/acessos/presentes"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.erro").value("Troque a senha provisória antes de usar o sistema."));

        // Senha atual errada, nova senha igual à atual ou fraca: recusadas
        diurna.perform(post("/api/senha").contentType(MediaType.APPLICATION_JSON).content("""
                { "senhaAtual": "errada123", "novaSenha": "MinhaSenha99" }"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erro").value("Senha atual incorreta."));
        diurna.perform(post("/api/senha").contentType(MediaType.APPLICATION_JSON).content("""
                { "senhaAtual": "Provisoria1", "novaSenha": "Provisoria1" }"""))
                .andExpect(status().isBadRequest());
        diurna.perform(post("/api/senha").contentType(MediaType.APPLICATION_JSON).content("""
                { "senhaAtual": "Provisoria1", "novaSenha": "12345678" }"""))
                .andExpect(status().isBadRequest());

        // Depois da troca: o token antigo deixa de valer e o novo usa o sistema normalmente
        String novo = trocarSenha(token, "Provisoria1", "MinhaSenha99");
        diurna.perform(get("/api/acessos/presentes")).andExpect(status().isUnauthorized());
        comToken(novo).perform(get("/api/acessos/presentes")).andExpect(status().isOk());
        semLogin.perform(post("/api/login").contentType(MediaType.APPLICATION_JSON).content("""
                { "usuario": "diurna", "senha": "MinhaSenha99" }"""))
                .andExpect(jsonPath("$.trocarSenha").value(false));
        // Primeiro acesso feito: a marca some da lista do administrador
        mvc.perform(get("/api/funcionarios"))
                .andExpect(jsonPath("$[?(@.usuario == 'diurna')].senhaProvisoria", org.hamcrest.Matchers.contains(false)));
    }


    @Test
    void senhaRedefinidaPeloAdministradorVoltaASerProvisoria() throws Exception {
        mvc.perform(put("/api/funcionarios/{id}", 2).contentType(MediaType.APPLICATION_JSON).content("""
                { "nome": "Carlos Porteiro", "usuario": "porteiro", "senha": "Redefinida1", "perfil": "PORTEIRO" }"""))
                .andExpect(status().isNoContent());
        semLogin.perform(post("/api/login").contentType(MediaType.APPLICATION_JSON).content("""
                { "usuario": "porteiro", "senha": "Redefinida1" }"""))
                .andExpect(jsonPath("$.trocarSenha").value(true));
    }

    @Test
    void statusRespondeSemLoginESemDadosPessoais() throws Exception {
        semLogin.perform(get("/api/status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ok"))
                .andExpect(jsonPath("$.banco").isNotEmpty())
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void cincoSenhasErradasBloqueiamOLogin() throws Exception {
        String errada = """
                { "usuario": "porteiro", "senha": "chute-errado" }""";
        for (int i = 0; i < 5; i++) {
            semLogin.perform(post("/api/login").header("X-Real-IP", "10.9.9.9")
                    .contentType(MediaType.APPLICATION_JSON).content(errada))
                    .andExpect(status().isUnauthorized());
        }
        // Bloqueado: nem a senha certa entra agora (por 15 minutos), vindo daquele aparelho
        semLogin.perform(post("/api/login").header("X-Real-IP", "10.9.9.9")
                .contentType(MediaType.APPLICATION_JSON).content("""
                        { "usuario": "porteiro", "senha": "1234" }"""))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.erro").value(org.hamcrest.Matchers.startsWith("Muitas tentativas")));
        // Outro aparelho continua entrando normalmente
        semLogin.perform(post("/api/login").header("X-Real-IP", "10.9.9.10")
                .contentType(MediaType.APPLICATION_JSON).content("""
                        { "usuario": "porteiro", "senha": "1234" }"""))
                .andExpect(status().isOk());
    }

    @Test
    void usuarioInexistenteRecebeAMesmaMensagemDeSenhaErrada() throws Exception {
        semLogin.perform(post("/api/login").header("X-Real-IP", "10.9.9.20")
                .contentType(MediaType.APPLICATION_JSON).content("""
                        { "usuario": "ninguem", "senha": "qualquer" }"""))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.erro").value("Usuário ou senha inválidos."));
    }

    @Test
    void senhaFracaNaoEAceitaParaFuncionario() throws Exception {
        postJson("/api/funcionarios", """
                { "nome": "Fulano", "usuario": "fulano", "senha": "12345678", "perfil": "PORTEIRO" }""")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.senha").value("A senha deve ter pelo menos 8 caracteres, com letras e números"));
        postJson("/api/funcionarios", """
                { "nome": "Fulano", "usuario": "fulano", "senha": "abc1", "perfil": "PORTEIRO" }""")
                .andExpect(status().isBadRequest());
        postJson("/api/funcionarios", """
                { "nome": "Fulano", "usuario": "fulano", "senha": "Portaria2026", "perfil": "PORTEIRO" }""")
                .andExpect(status().isCreated());
    }

    @Test
    void respostasDaApiTrazemCabecalhosDeSeguranca() throws Exception {
        mvc.perform(get("/api/moradores"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header()
                        .string("X-Content-Type-Options", "nosniff"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header()
                        .string("Cache-Control", "no-store"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header()
                        .string("X-Frame-Options", "DENY"));
        // O console do H2 (só no desenvolvimento) é montado com frames da própria página
        semLogin.perform(get("/h2-console/"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header()
                        .string("X-Frame-Options", "SAMEORIGIN"));
    }

    // ---------- Entrada ----------

    @Test
    void visitaRegistradaApareceEmPresentes() throws Exception {
        entradaDaAna().andExpect(status().isCreated())
                .andExpect(jsonPath("$.nome").value("Ana Paula Rosa"))
                .andExpect(jsonPath("$.detalhe").value("Visita a Benedita Aparecida Rosa"))
                .andExpect(jsonPath("$.unidade").value("Ala São José - Quarto 04"))
                .andExpect(jsonPath("$.saida").doesNotExist());

        mvc.perform(get("/api/acessos/presentes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].nome").value("Ana Paula Rosa"));
    }

    @Test
    void mesmoVisitanteNaoEntraDuasVezes() throws Exception {
        entradaDaAna().andExpect(status().isCreated());
        entradaDaAna().andExpect(status().isConflict())
                .andExpect(jsonPath("$.erro").value("Ana Paula Rosa já consta entre as pessoas presentes."));
    }

    @Test
    void visitanteSoVisitaMoradorVinculado() throws Exception {
        // Ana (1) não é visitante do José Carlos (2)
        postJson("/api/acessos/entrada", """
                { "objetivo": "VISITA", "visitanteId": 1, "moradorId": 2 }""")
                .andExpect(status().isConflict());
    }

    @Test
    void veiculoPrecisaSerDoVisitante() throws Exception {
        // O Onix (3) é do Ricardo, não da Ana
        postJson("/api/acessos/entrada", """
                { "objetivo": "VISITA", "visitanteId": 1, "moradorId": 1, "veiculoId": 3 }""")
                .andExpect(status().isConflict());
    }

    @Test
    void doacaoExigeOsItens() throws Exception {
        postJson("/api/acessos/entrada", """
                { "objetivo": "DOACAO", "nome": "Padaria Central" }""")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erro").value("Descreva os itens doados."));
    }

    @Test
    void mesmoCpfNaoEntraDuasVezesEmDoacaoOuOutros() throws Exception {
        String doacao = """
                { "objetivo": "DOACAO", "nome": "João da Padaria", "documento": "529.982.247-25", "descricao": "Pães" }""";
        postJson("/api/acessos/entrada", doacao).andExpect(status().isCreated());
        postJson("/api/acessos/entrada", doacao).andExpect(status().isConflict());
    }

    // ---------- Saída ----------

    @Test
    void saidaTiraDePresentesESoPodeSerRegistradaUmaVez() throws Exception {
        int id = idDe(entradaDaAna());

        mvc.perform(put("/api/acessos/{id}/saida", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.saida").exists());
        mvc.perform(get("/api/acessos/presentes")).andExpect(jsonPath("$", hasSize(0)));

        mvc.perform(put("/api/acessos/{id}/saida", id)).andExpect(status().isConflict());
    }

    @Test
    void saidaRegistradaPorEnganoPodeSerDesfeita() throws Exception {
        int id = idDe(entradaDaAna());
        mvc.perform(put("/api/acessos/{id}/saida", id)).andExpect(status().isOk());

        mvc.perform(delete("/api/acessos/{id}/saida", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.saida").doesNotExist());
        mvc.perform(get("/api/acessos/presentes")).andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void naoDesfazSaidaSeOMesmoCpfJaEntrouDeNovo() throws Exception {
        int id = idDe(postJson("/api/acessos/entrada", """
                { "objetivo": "DOACAO", "nome": "João da Padaria", "documento": "529.982.247-25", "descricao": "Pães" }"""));
        mvc.perform(put("/api/acessos/{id}/saida", id)).andExpect(status().isOk());
        postJson("/api/acessos/entrada", """
                { "objetivo": "OUTROS", "nome": "João da Padaria", "documento": "529.982.247-25", "finalidade": "BAZAR" }""")
                .andExpect(status().isCreated());

        mvc.perform(delete("/api/acessos/{id}/saida", id)).andExpect(status().isConflict());
    }

    @Test
    void buscarPelaPalavraNullNaoTrazTudo() throws Exception {
        mvc.perform(get("/api/acessos").param("busca", "null")).andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void registraQualFuncionarioFezAEntradaEASaida() throws Exception {
        // A entrada é registrada pelo administrador (o "mvc" destes testes)
        int id = idDe(entradaDaAna().andExpect(jsonPath("$.entradaPor").value("Administrador"))
                .andExpect(jsonPath("$.saidaPor").doesNotExist()));

        // A saída, pelo porteiro, em outro login
        MockMvc porteiro = comToken(tokenDe("porteiro", "1234"));
        porteiro.perform(put("/api/acessos/{id}/saida", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.entradaPor").value("Administrador"))
                .andExpect(jsonPath("$.saidaPor").value("Carlos Porteiro"));

        // Desfazer a saída apaga também quem a registrou
        porteiro.perform(delete("/api/acessos/{id}/saida", id))
                .andExpect(jsonPath("$.saidaPor").doesNotExist());

        // Dá para buscar pelo nome do porteiro na consulta
        mvc.perform(get("/api/acessos").param("busca", "administrador"))
                .andExpect(jsonPath("$[0].nome").value("Ana Paula Rosa"));
    }

    @Test
    void guardaOIdDaContaQueRegistrouMesmoSeOFuncionarioForDesativado() throws Exception {
        int id = idDe(postJson("/api/funcionarios", """
                { "nome": "Porteiro Folguista", "usuario": "folguista", "senha": "Provisoria1", "perfil": "PORTEIRO" }""")
                .andExpect(status().isCreated()));
        MockMvc folguista = comToken(trocarSenha(tokenDe("folguista", "Provisoria1"), "Provisoria1", "MinhaSenha99"));
        int acesso = idDe(folguista.perform(post("/api/acessos/entrada").contentType(MediaType.APPLICATION_JSON)
                .content("""
                        { "objetivo": "VISITA", "visitanteId": 1, "moradorId": 1 }""")));
        folguista.perform(put("/api/acessos/{id}/saida", acesso)).andExpect(status().isOk());

        mvc.perform(delete("/api/funcionarios/{id}", id)).andExpect(status().isNoContent());

        var registro = acessos.findById((long) acesso).orElseThrow();
        org.junit.jupiter.api.Assertions.assertEquals(Long.valueOf(id), registro.getEntradaPorId());
        org.junit.jupiter.api.Assertions.assertEquals(Long.valueOf(id), registro.getSaidaPorId());
        org.junit.jupiter.api.Assertions.assertEquals("Porteiro Folguista", registro.getEntradaPor());
    }

    @Test
    void saidaAntigaNaoPodeSerDesfeita() throws Exception {
        // O acesso 1 do exemplo saiu há dois dias
        mvc.perform(delete("/api/acessos/{id}/saida", 1)).andExpect(status().isConflict());
    }

    // ---------- Consulta ----------

    @Test
    void buscaIgnoraAcentosEMaiusculas() throws Exception {
        mvc.perform(get("/api/acessos").param("busca", "JOSE carlos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].nome").value("Ricardo Pereira"));
    }

    @Test
    void consultaFiltraPeloPeriodo() throws Exception {
        mvc.perform(get("/api/acessos")).andExpect(jsonPath("$", hasSize(4)));
        mvc.perform(get("/api/acessos").param("de", "2000-01-01").param("ate", "2000-01-31"))
                .andExpect(jsonPath("$", hasSize(0)));
        mvc.perform(get("/api/acessos").param("de", "2026-02-01").param("ate", "2026-01-01"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void porteiroSoVeOsAcessosQueEleRegistrou() throws Exception {
        MockMvc porteiro = comToken(tokenDe("porteiro", "1234"));

        // Os 4 acessos do exemplo não têm autoria: o porteiro não vê nenhum, o administrador vê todos
        porteiro.perform(get("/api/acessos")).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));

        // Entrada feita pelo administrador: ainda não é do porteiro
        int id = idDe(entradaDaAna());
        porteiro.perform(get("/api/acessos")).andExpect(jsonPath("$", hasSize(0)));

        // O porteiro registra a saída: passa a ver esse acesso
        porteiro.perform(put("/api/acessos/{id}/saida", id)).andExpect(status().isOk());
        porteiro.perform(get("/api/acessos"))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].nome").value("Ana Paula Rosa"));

        // Uma entrada feita por ele mesmo também aparece
        porteiro.perform(post("/api/acessos/entrada").contentType(MediaType.APPLICATION_JSON).content("""
                { "objetivo": "DOACAO", "nome": "Padaria Central", "descricao": "Pães" }"""))
                .andExpect(status().isCreated());
        porteiro.perform(get("/api/acessos")).andExpect(jsonPath("$", hasSize(2)));

        // O administrador continua vendo tudo
        mvc.perform(get("/api/acessos")).andExpect(jsonPath("$", hasSize(6)));
    }

    // ---------- Cadastros ----------

    @Test
    void cpfInvalidoVoltaComOCampoIndicado() throws Exception {
        postJson("/api/moradores", """
                { "nome": "Fulano", "unidade": "Ala A - Quarto 1", "cpf": "123" }""")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.cpf").exists());
    }

    @Test
    void listasVemEmOrdemAlfabetica() throws Exception {
        mvc.perform(get("/api/visitantes"))
                .andExpect(jsonPath("$[0].nome").value("Ana Paula Rosa"))
                .andExpect(jsonPath("$[1].nome").value("Juliana Santos"))
                .andExpect(jsonPath("$[1].moradores", hasSize(2)));
    }

    @Test
    void editarFuncionarioSemSenhaMantemASenhaAtual() throws Exception {
        mvc.perform(put("/api/funcionarios/{id}", 2).contentType(MediaType.APPLICATION_JSON).content("""
                { "nome": "Carlos da Portaria", "usuario": "porteiro", "senha": null, "perfil": "PORTEIRO" }"""))
                .andExpect(status().isNoContent());

        postJson("/api/login", """
                { "usuario": "porteiro", "senha": "1234" }""")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Carlos da Portaria"));
    }

    @Test
    void novoFuncionarioPrecisaDeSenha() throws Exception {
        postJson("/api/funcionarios", """
                { "nome": "Maria", "usuario": "maria", "senha": "", "perfil": "PORTEIRO" }""")
                .andExpect(status().isBadRequest());
    }

    @Test
    void oUnicoAdministradorNaoPodeSerDesativadoNemRebaixado() throws Exception {
        mvc.perform(delete("/api/funcionarios/{id}", 1)).andExpect(status().isConflict());

        mvc.perform(put("/api/funcionarios/{id}", 1).contentType(MediaType.APPLICATION_JSON).content("""
                { "nome": "Administrador", "usuario": "admin", "senha": null, "perfil": "PORTEIRO" }"""))
                .andExpect(status().isConflict());
    }

    // ---------- Formato de erro ----------

    @Test
    void rotaInexistenteDevolve404NoFormatoPadrao() throws Exception {
        mvc.perform(get("/api/nao-existe"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.erro").value("Recurso não encontrado."));
    }

    // ---------- Morador desligado (exclusão lógica) ----------

    @Test
    void moradorDesligadoSaiDaListaMasContinuaNoBanco() throws Exception {
        // Maria (3) deixa o Lar: some da lista de uso diário, mas o cadastro continua guardado
        mvc.perform(delete("/api/moradores/3")).andExpect(status().isNoContent());

        mvc.perform(get("/api/moradores"))
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[*].nome", org.hamcrest.Matchers.not(org.hamcrest.Matchers.hasItem("Maria das Graças Lima"))));
        mvc.perform(get("/api/moradores?desligados=true"))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].nome").value("Maria das Graças Lima"))
                .andExpect(jsonPath("$[0].desligadoEm").exists());
        mvc.perform(get("/api/moradores/3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cpf").value("333.444.555-66"));

        // A Juliana continua vinculada a ela (o histórico não se perde)
        mvc.perform(get("/api/visitantes/4"))
                .andExpect(jsonPath("$.moradores", hasSize(2)))
                .andExpect(jsonPath("$.moradores[?(@.id == 3)].desligado").value(true));
    }

    @Test
    void moradorComVisitasPodeSerDesligadoENaoRecebeMaisVisitas() throws Exception {
        // A Benedita (1) já tem visitas no histórico: antes não podia ser excluída; agora é desligada
        mvc.perform(delete("/api/moradores/1")).andExpect(status().isNoContent());

        entradaDaAna().andExpect(status().isConflict())
                .andExpect(jsonPath("$.erro").value(org.hamcrest.Matchers.startsWith("O cadastro de Benedita Aparecida Rosa foi desligado em")));
        postJson("/api/visitantes", """
                { "nome": "Nova Visita", "documento": "935.411.347-80", "telefone": "(15) 3221-0000",
                  "vinculo": "AMIGO", "moradorIds": [1] }""")
                .andExpect(status().isConflict());

        // Editar a Ana mantendo o vínculo antigo continua permitido
        mvc.perform(put("/api/visitantes/1").contentType(MediaType.APPLICATION_JSON).content("""
                { "nome": "Ana Paula Rosa", "documento": "123.456.789-00", "telefone": "(15) 99812-3344",
                  "vinculo": "FAMILIAR", "moradorIds": [1] }"""))
                .andExpect(status().isNoContent());
    }

    @Test
    void naoDesligaMoradorComVisitaEmAndamento() throws Exception {
        entradaDaAna().andExpect(status().isCreated());
        mvc.perform(delete("/api/moradores/1"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.erro").value(org.hamcrest.Matchers.startsWith("Há uma visita em andamento")));
    }

    @Test
    void moradorDesligadoPodeSerReativado() throws Exception {
        // O porteiro não desliga; só o administrador
        comToken(tokenDe("porteiro", "1234")).perform(delete("/api/moradores/2"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.erro").value("Apenas o administrador pode desligar um morador."));
        mvc.perform(get("/api/moradores")).andExpect(jsonPath("$", hasSize(3)));

        mvc.perform(delete("/api/moradores/2")).andExpect(status().isNoContent());
        mvc.perform(delete("/api/moradores/2")).andExpect(status().isConflict());

        // Cadastrar de novo com o mesmo CPF orienta a reativar
        postJson("/api/moradores", """
                { "nome": "José Carlos Pereira", "unidade": "Ala São José - Quarto 07", "cpf": "222.333.444-55" }""")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.erro").value(org.hamcrest.Matchers.containsString("o administrador pode reativá-lo")));

        // O porteiro não reativa; só o administrador
        comToken(tokenDe("porteiro", "1234")).perform(put("/api/moradores/2/reativar"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.erro").value("Apenas o administrador pode reativar um morador desligado."));

        mvc.perform(put("/api/moradores/2/reativar")).andExpect(status().isNoContent());
        mvc.perform(get("/api/moradores")).andExpect(jsonPath("$", hasSize(3)));
        mvc.perform(put("/api/moradores/2/reativar")).andExpect(status().isConflict());
    }

    // ---------- Visitante, veículo e funcionário desativados (exclusão lógica) ----------

    @Test
    void visitanteDesativadoSaiDaListaENaoEntraMais() throws Exception {
        // O porteiro não desativa; só o administrador
        comToken(tokenDe("porteiro", "1234")).perform(delete("/api/visitantes/2"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.erro").value("Apenas o administrador pode desativar um visitante."));

        // Marcos (2) já tem vínculo com o Uno: antes não podia ser excluído; agora é desativado
        mvc.perform(delete("/api/visitantes/2")).andExpect(status().isNoContent());
        mvc.perform(delete("/api/visitantes/2")).andExpect(status().isConflict());

        mvc.perform(get("/api/visitantes")).andExpect(jsonPath("$", hasSize(3)));
        mvc.perform(get("/api/visitantes?desativados=true"))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].nome").value("Marcos Rosa"))
                .andExpect(jsonPath("$[0].desativadoEm").exists());
        // O veículo da família continua mostrando o Marcos, marcado como desativado
        mvc.perform(get("/api/veiculos/1"))
                .andExpect(jsonPath("$.pessoas", hasSize(2)))
                .andExpect(jsonPath("$.pessoas[?(@.id == 2)].desativado").value(true));

        postJson("/api/acessos/entrada", """
                { "objetivo": "VISITA", "visitanteId": 2, "moradorId": 1 }""")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.erro").value(org.hamcrest.Matchers.startsWith("O cadastro de Marcos Rosa foi desativado em")));
        postJson("/api/veiculos", """
                { "placa": "ABC1D23", "marca": "Fiat", "modelo": "Mobi", "cor": "Branco", "tipo": "VISITANTE",
                  "responsavel": null, "pessoaIds": [2] }""")
                .andExpect(status().isConflict());
        postJson("/api/visitantes", """
                { "nome": "Marcos Rosa", "documento": "234.567.890-11", "telefone": "(15) 99812-5566",
                  "vinculo": "FAMILIAR", "moradorIds": [1] }""")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.erro").value(org.hamcrest.Matchers.containsString("O administrador pode reativá-lo")));

        comToken(tokenDe("porteiro", "1234")).perform(put("/api/visitantes/2/reativar"))
                .andExpect(status().isForbidden());
        mvc.perform(put("/api/visitantes/2/reativar")).andExpect(status().isNoContent());
        mvc.perform(get("/api/visitantes")).andExpect(jsonPath("$", hasSize(4)));
        mvc.perform(put("/api/visitantes/2/reativar")).andExpect(status().isConflict());
    }

    @Test
    void naoDesativaVisitantePresente() throws Exception {
        entradaDaAna().andExpect(status().isCreated());
        mvc.perform(delete("/api/visitantes/1"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.erro").value(org.hamcrest.Matchers.startsWith("Ana Paula Rosa está entre as pessoas presentes")));
    }

    @Test
    void veiculoDesativadoSaiDaListaENaoEntraMais() throws Exception {
        // Com o carro presente, não dá para desativar
        int acesso = idDe(postJson("/api/acessos/entrada", """
                { "objetivo": "VISITA", "visitanteId": 3, "moradorId": 2, "veiculoId": 3 }""")
                .andExpect(status().isCreated()));
        mvc.perform(delete("/api/veiculos/3")).andExpect(status().isConflict());
        mvc.perform(put("/api/acessos/{id}/saida", acesso)).andExpect(status().isOk());

        comToken(tokenDe("porteiro", "1234")).perform(delete("/api/veiculos/3"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.erro").value("Apenas o administrador pode desativar um veículo."));
        // O Onix já tem acesso no histórico: antes não podia ser excluído; agora é desativado
        mvc.perform(delete("/api/veiculos/3")).andExpect(status().isNoContent());

        mvc.perform(get("/api/veiculos")).andExpect(jsonPath("$", hasSize(2)));
        mvc.perform(get("/api/veiculos?desativados=true"))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].placa").value("EQR4521"));
        postJson("/api/acessos/entrada", """
                { "objetivo": "VISITA", "visitanteId": 3, "moradorId": 2, "veiculoId": 3 }""")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.erro").value(org.hamcrest.Matchers.startsWith("O veículo EQR4521 foi desativado em")));
        postJson("/api/veiculos", """
                { "placa": "EQR-4521", "marca": "Chevrolet", "modelo": "Onix", "cor": "Vermelho", "tipo": "VISITANTE",
                  "responsavel": null, "pessoaIds": [3] }""")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.erro").value(org.hamcrest.Matchers.containsString("O administrador pode reativá-lo")));

        comToken(tokenDe("porteiro", "1234")).perform(put("/api/veiculos/3/reativar"))
                .andExpect(status().isForbidden());
        mvc.perform(put("/api/veiculos/3/reativar")).andExpect(status().isNoContent());
        mvc.perform(get("/api/veiculos")).andExpect(jsonPath("$", hasSize(3)));
    }

    @Test
    void funcionarioDesativadoNaoEntraMaisEPodeSerReativado() throws Exception {
        int id = idDe(postJson("/api/funcionarios", """
                { "nome": "Porteira Diarista", "usuario": "diarista", "senha": "Diarista2026", "perfil": "PORTEIRO" }""")
                .andExpect(status().isCreated()));
        trocarSenha(tokenDe("diarista", "Diarista2026"), "Diarista2026", "MinhaSenha99");

        mvc.perform(delete("/api/funcionarios/{id}", id)).andExpect(status().isNoContent());
        semLogin.perform(post("/api/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"usuario\": \"diarista\", \"senha\": \"MinhaSenha99\" }"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.erro").value("Este usuário foi desativado. Fale com o administrador."));

        mvc.perform(get("/api/funcionarios")).andExpect(jsonPath("$[*].usuario", org.hamcrest.Matchers.not(org.hamcrest.Matchers.hasItem("diarista"))));
        mvc.perform(get("/api/funcionarios?desativados=true"))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].usuario").value("diarista"));
        // O nome de usuário continua reservado para ela
        postJson("/api/funcionarios", """
                { "nome": "Outra Pessoa", "usuario": "diarista", "senha": "Outra2026x", "perfil": "PORTEIRO" }""")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.erro").value(org.hamcrest.Matchers.containsString("Reative o cadastro")));

        mvc.perform(put("/api/funcionarios/{id}/reativar", id)).andExpect(status().isNoContent());
        tokenDe("diarista", "MinhaSenha99");
    }

    @Test
    void administradorNaoDesativaOProprioCadastro() throws Exception {
        postJson("/api/funcionarios", """
                { "nome": "Segunda Administradora", "usuario": "admin2", "senha": "Admin2026x", "perfil": "ADMINISTRADOR" }""")
                .andExpect(status().isCreated());
        mvc.perform(delete("/api/funcionarios/{id}", 1))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.erro").value("Você não pode desativar o seu próprio cadastro."));
    }

    // ---------- Apoio ----------

    private String tokenDe(String usuario, String senha) throws Exception {
        String resposta = semLogin.perform(post("/api/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"usuario\": \"" + usuario + "\", \"senha\": \"" + senha + "\" }"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(resposta, "$.token");
    }

    /** Troca a senha de quem está logado com este token e devolve o token novo. */
    private String trocarSenha(String token, String atual, String nova) throws Exception {
        String resposta = comToken(token).perform(post("/api/senha").contentType(MediaType.APPLICATION_JSON)
                .content("{ \"senhaAtual\": \"" + atual + "\", \"novaSenha\": \"" + nova + "\" }"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.trocarSenha").value(false))
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(resposta, "$.token");
    }

    private MockMvc comToken(String token) {
        return MockMvcBuilders.webAppContextSetup(contexto)
                .addFilters(contexto.getBean(com.portaria.config.CabecalhosSegurancaFilter.class))
                .defaultRequest(get("/").header("Authorization", "Bearer " + token))
                .build();
    }

    private ResultActions postJson(String url, String corpo) throws Exception {
        return mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(corpo));
    }

    /** Ana (visitante 1) visita a Benedita (moradora 1), a pé. */
    private ResultActions entradaDaAna() throws Exception {
        return postJson("/api/acessos/entrada", """
                { "objetivo": "VISITA", "visitanteId": 1, "moradorId": 1 }""");
    }

    private int idDe(ResultActions resposta) throws Exception {
        return JsonPath.read(resposta.andReturn().getResponse().getContentAsString(), "$.id");
    }
}
