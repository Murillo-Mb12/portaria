# Portaria LSVP

Sistema de controle de entrada e saída do **Lar São Vicente de Paulo (LSVP)**, instituição de longa
permanência para idosos de Sorocaba (SP).

Projeto Integrador do curso de Tecnologia em Análise e Desenvolvimento de Sistemas (AMS) da
Faculdade de Tecnologia de Sorocaba (Fatec Sorocaba), 2026.

## Sobre o projeto

A portaria do Lar anotava em papel as entradas e saídas de visitantes, veículos e pessoas que
traziam doações. Esses registros eram difíceis de organizar e de consultar.

O sistema substitui as anotações por registros digitais padronizados. Cada entrada e cada saída
ficam com data, horário, objetivo e o funcionário que fez o registro. Assim, a portaria consegue
ver as pessoas presentes, consultar o histórico e emitir relatórios por período.

O sistema roda em **um único computador, o da portaria**, compartilhado pelos porteiros. No modo
padrão, nenhum outro aparelho da rede consegue abrir a tela.

## Funcionalidades

- **Cadastros:** moradores, visitantes, veículos e funcionários.
- **Nenhum cadastro é apagado:** o morador que deixa o Lar é desligado; o visitante, o veículo e o
  funcionário que deixam de ser usados são desativados. Eles saem das telas do dia a dia, mas
  continuam no banco com o histórico de acessos, para consultas e levantamentos futuros. O
  funcionário desativado não entra mais no sistema. Só o administrador desliga, desativa e reativa.
- **Vínculos:** cada visitante (familiar, cuidador ou amigo) é ligado aos moradores que pode
  visitar, e cada veículo de visitante às pessoas que o usam.
- **Entrada e saída:** cada entrada tem um objetivo:
  - **visita** a um morador vinculado ao visitante;
  - **doação**, com quem trouxe e quais produtos;
  - **outros**: bazar, igreja, reunião com a equipe, imprensa ou outro.

  O veículo é opcional. A mesma pessoa e o mesmo veículo não entram duas vezes sem sair.
  Uma saída marcada por engano pode ser desfeita em até 10 minutos.
- **Pessoas presentes:** lista de quem entrou e ainda não saiu, com o tempo de permanência.
- **Consulta de acessos:** busca por nome, placa, morador visitado ou funcionário, por período.
- **Relatórios:** totais de visitas, doações e outros, com impressão e exportação em planilha.
- **Autoria:** cada registro guarda o nome e o número da conta de quem fez a entrada e a saída.

As doações ficam registradas como conferência para a equipe do Lar. O estoque dos produtos é
controlado pela instituição em outro sistema, que não faz parte deste projeto.

## Perfis de usuário

| Perfil | O que pode fazer |
|---|---|
| **Porteiro** | Registrar entradas e saídas, cadastrar e editar moradores, visitantes e veículos, consultar e emitir relatórios só dos acessos que ele registrou |
| **Administrador** | Tudo o que o porteiro faz e, além disso, consultar e emitir relatórios dos acessos de todos os funcionários, desligar ou desativar e reativar cadastros e cadastrar os funcionários |

## Segurança e proteção de dados

- **Primeiro acesso:** a senha definida pelo administrador é provisória. No primeiro login, a
  pessoa precisa criar uma senha própria antes de usar o sistema. Até lá, aparece na lista de
  funcionários como "Aguardando primeiro acesso".
- **Senhas:** pelo menos 8 caracteres, com letras e números. Ficam guardadas apenas como hash BCrypt.
- **Bloqueio:** cinco senhas erradas seguidas bloqueiam o usuário por 15 minutos.
- **Computador compartilhado:** a sessão termina ao clicar em Sair, depois de 30 minutos sem uso
  ou, no máximo, 12 horas após o login.
- **Rede:** no modo padrão, o sistema só aceita conexões do próprio computador da portaria.
- **Instalação do Lar:** começa vazia, sem dados nem usuários de demonstração.
- **Cópias de segurança:** diárias, gravadas fora do computador e guardadas por 30 dias.

## Tecnologias

| Parte | Tecnologias |
|---|---|
| Back-end | Java 17+, Spring Boot 3.5, Spring Data JPA e Hibernate, Bean Validation |
| Front-end | Angular 21, TypeScript |
| Banco de dados | PostgreSQL 16 na instalação; H2 em memória no desenvolvimento |
| Estrutura do banco | Flyway (migrações versionadas) |
| Implantação | Docker e Docker Compose, com Nginx servindo as telas |

## Como executar

### No computador do Lar (com Docker)

O passo a passo completo, incluindo primeiro acesso, cópias de segurança e atualização, está em
[INSTALACAO-LAR.md](INSTALACAO-LAR.md). Em resumo:

1. Instale o Docker Desktop.
2. Copie o arquivo `.env.exemplo` para `.env` e preencha `DB_PASSWORD` (senha do banco) e
   `ADMIN_SENHA_INICIAL` (senha provisória do administrador).
3. Na pasta do projeto, rode:
   ```bash
   docker compose up -d --build
   ```
4. Abra http://localhost:4200 e entre com o usuário `admin` e a senha provisória.

### Para desenvolvimento

O back-end precisa do JDK 17 ou superior; o front-end, do Node.js 20.19+ ou 22.12+.

```bash
cd backend
mvnw.cmd spring-boot:run
```

```bash
cd frontend
npm install
npm start
```

A tela abre em http://localhost:4200 e a API em http://localhost:8080. Sem configuração, o
back-end usa o banco H2 em memória com dados fictícios de demonstração (usuários `admin` /
`admin123` e `porteiro` / `1234`). Para usar o PostgreSQL, veja os comentários em `.env.exemplo`.

## Testes

```bash
cd backend
mvnw.cmd test
```

```bash
cd frontend
npm test -- --watch=false
```

São 55 testes automatizados no back-end e 12 no front-end. Os resultados da validação técnica
(testes no PostgreSQL, instalação nova e tempo de resposta) estão em [docs/VALIDACAO.md](docs/VALIDACAO.md).

## Estrutura do repositório

```
portaria/
├── backend/                  API REST em Java + Spring Boot
├── frontend/                 Telas em Angular, servidas pelo Nginx na instalação
├── scripts/                  Cópia de segurança, restauração e agendamento do backup
├── docs/                     Monografia e registro de validação
├── docker-compose.yml        Instalação com Docker (banco, API e telas)
├── .env.exemplo              Modelo das configurações locais
└── INSTALACAO-LAR.md         Guia de instalação para a equipe do Lar
```

## Documentação

- [Guia de instalação para o Lar](INSTALACAO-LAR.md)
- [Registro de validação técnica](docs/VALIDACAO.md)
- [Monografia do projeto](docs/PI-Monografia-Portaria-LSVP.docx)

## Equipe

- Antonio Ferreira da Silva
- Felipe Kenji Sawada Nagai
- Miguel Oliveira Goes
- Murillo Martins Biazio

**Orientadores:** Prof. André Cassulino Araújo Souza e Prof. Antônio Cesar de Barros Munari.
