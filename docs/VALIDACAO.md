# Registro de validação técnica (26/11/2026)

Verificações feitas pela equipe no computador de desenvolvimento, **antes** da instalação no Lar.
Elas mostram que o sistema funciona tecnicamente; **não substituem** um período de uso acompanhado
pelos porteiros e pela administração do Lar, que ainda não aconteceu.

## Ambiente

| Item | Valor |
|---|---|
| Processador | AMD Ryzen 5 4600G (6 núcleos) |
| Memória | 13,9 GB utilizáveis |
| Disco | SSD |
| Sistema | Windows 11 Pro + Docker Desktop (Docker 29.9.3) |
| Banco | PostgreSQL 16.16 (imagem `postgres:16`) |
| Versão testada | código do repositório em 26/11/2026 (migrações V1 a V8) |

O computador da portaria pode ser mais lento; os números abaixo valem para este ambiente.

## 1. Testes automatizados

| Onde | Resultado |
|---|---|
| Back-end no H2 (`mvnw test`) | 45 de 45 aprovados |
| Back-end no **PostgreSQL 16 real** (perfil `postgre,demonstracao`, banco vazio, migrações V1 a V8 aplicadas do zero) | 45 de 45 aprovados |
| Front-end (`npm test`) | 12 de 12 aprovados |

## 2. Instalação nova (como no Lar)

Instalação com `docker compose up -d --build`, `.env` com `DB_PASSWORD` e `ADMIN_SENHA_INICIAL` próprios.

| Verificação | Resultado |
|---|---|
| Contêineres e `/api/status` | `frontend` (healthy) e `{"banco":"PostgreSQL","status":"ok"}` |
| Migrações aplicadas | V1, V3 a V8 (sem a V2 de demonstração) |
| Dados iniciais | 1 funcionário (`admin`, senha provisória, hash BCrypt); 0 moradores, visitantes, veículos e acessos |
| Senha provisória nos registros (logs) | Não aparece |
| API ligada sem o perfil `postgre` e com `EXIGIR_POSTGRESQL=true` | Recusa ligar: "Esta instalação exige o PostgreSQL, mas o sistema ligou com 'H2'" |

## 3. Fluxos depois da instalação

`scripts/dev/validacao-pos-instalacao.mjs`, pela mesma porta do navegador (Nginx → API → banco): **24 de 24 OK**.

Status e banco; acesso sem login recusado (401); primeiro login do administrador com senha provisória;
bloqueio das telas até a troca (403); troca da senha; senha provisória deixa de valer; cadastro de
porteiro; primeiro login do porteiro com troca obrigatória; porteiro sem acesso a Funcionários (403);
cadastro de morador, visitante e veículo vinculados; entrada de visita com veículo; bloqueio de
duplicidade (409); saída com veículo; entrada e saída sem veículo; doação com itens; doação sem itens
recusada (400); lista de pessoas presentes; relatório do dia; consulta pelo nome do porteiro; token
inválido depois de sair (401).

Na tela (navegador): login com senha provisória abre "Defina a sua senha"; tentar abrir outra tela
volta para a troca; depois da troca, abre Entrada e saída. "Baixar planilha" gerou o arquivo .csv
com cabeçalho e os 3 registros do dia. No banco, cada registro guardou o nome e o id da conta que fez
a entrada e a saída.

## 4. Tempo de resposta

Banco preenchido com volume simulado: **60.023 acessos** em 709 dias (cerca de 85 por dia),
3.001 visitantes, 301 moradores, 500 veículos e 21 pessoas presentes. Medido pela porta do navegador
(`scripts/dev/medir-desempenho.mjs`), uma chamada por vez.

| Operação | Repetições | Mediana | p95 | Máximo |
|---|---|---|---|---|
| Login (BCrypt) | 5 | 71 ms | 233 ms | 233 ms |
| Pessoas presentes (21 registros) | 30 | 11 ms | 16 ms | 17 ms |
| Movimento do dia (23 registros) | 30 | 11 ms | 14 ms | 33 ms |
| Relatório dos últimos 30 dias (2.550 registros) | 30 | 40 ms | 78 ms | 102 ms |
| Consulta por nome em todo o histórico | 30 | 458 ms | 630 ms | 748 ms |
| Lista de visitantes (3.001 registros) | 30 | 35 ms | 50 ms | 128 ms |
| Registrar entrada | 20 | 10 ms | 11 ms | 81 ms |
| Registrar saída | 20 | 10 ms | 12 ms | 29 ms |

Todas abaixo de 2 segundos (RNF de desempenho) neste ambiente. Não foi medido o uso com várias
pessoas ao mesmo tempo (o sistema é usado num único computador) nem o tempo de desenho da tela no navegador.

## 5. Tempo para voltar a funcionar

| Situação | Tempo até o sistema responder |
|---|---|
| Abrir o Docker Desktop com os contêineres já instalados | 24 s (motor do Docker pronto em 15 s) |
| Desligar e religar os contêineres (`down` + `up -d`), 3 vezes | 18,7 s, 18,5 s e 18,6 s |

Não foi medida uma reinicialização completa do computador (inclui o Windows ligando e o login do
usuário); por isso o retorno em até 2 minutos depois de religar o computador continua como **meta**.

## 6. Cópia de segurança, atualização e volta de versão

| Verificação | Resultado |
|---|---|
| `scripts/backup.ps1` | Cópia de 21,3 KB gerada, conferida (8 tabelas) e gravada nas duas pastas |
| `scripts/restaurar.ps1 -Teste` (banco separado e temporário) | Restaurada em 4 s, com as mesmas contagens do banco em uso |
| Os dois scripts sem o `docker` no PATH (como no Agendador de Tarefas) e com caminho relativo | Funcionaram: o script encontra o Docker Desktop sozinho |
| Atualização de um banco existente (V1 a V6) para esta versão | V7 e V8 aplicadas; dados mantidos (10 acessos, 4 visitantes) |
| Volta à versão anterior (`restaurar.ps1 -NaoLigar` + código anterior) | Banco de volta à versão 6, dados mantidos, login funcionando; 12 s com as imagens já montadas |

O agendamento diário (`scripts/agendar-backup.ps1`) não foi registrado neste computador de
desenvolvimento; ele deve ser ligado e acompanhado no computador do Lar.

## 7. Revisão pós-banca (11/12/2026)

Mudanças: o morador passa a ser desligado em vez de excluído (migração V9), só o administrador
desliga e reativa moradores, e o porteiro consulta e emite relatórios apenas dos acessos que registrou.
Na sequência, a mesma regra passou a valer para visitantes, veículos e funcionários (migração V10):
o cadastro é desativado em vez de excluído, só o administrador desativa e reativa, e o funcionário
desativado não consegue mais entrar no sistema.

| Verificação | Resultado |
|---|---|
| Back-end no H2 (`mvnw test`) | 55 de 55 aprovados |
| Back-end no PostgreSQL 16.16 (perfil `postgre,demonstracao`, banco vazio, migrações V1 a V10 aplicadas do zero) | 55 de 55 aprovados |
| Front-end (`npm test`) e `ng build` | 12 de 12 aprovados; build sem erros |
| Telas de visitantes, veículos e funcionários (navegador, administrador) | Desativar leva o cadastro para a lista Desativados, com a data; o veículo continua mostrando a pessoa desativada; o porteiro desativado recebe "Este usuário foi desativado. Fale com o administrador." ao entrar |

### Impressão do relatório

Relatório do mês com 56 acessos (3 visitas, 52 doações, 1 outros), impresso em PDF A4 pelo
mecanismo de impressão do navegador, acionado de forma automatizada.

| Cenário | Resultado |
|---|---|
| Microsoft Edge 158, administrador | 3 páginas; cabeçalho com logotipo, período e quem emitiu; sem menu lateral e filtros; cabeçalho da tabela repetido; nenhuma linha cortada |
| Google Chrome 158, administrador | Igual ao Edge |
| Edge 158, administrador, tema escuro | Impressão com fundo branco |
| Edge 158, porteiro | 1 página com os 6 acessos registrados por ele e o aviso "Acessos registrados por …" |

A impressão em papel não foi testada; deve ser conferida na impressora da portaria durante a implantação.
