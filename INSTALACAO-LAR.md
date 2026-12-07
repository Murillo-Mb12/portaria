# Instalar a Portaria no computador do Lar (com Docker)

O Docker roda o sistema inteiro (banco PostgreSQL, API e telas) dentro de "contêineres".
O computador **não precisa** de Java, Node.js nem PostgreSQL instalados. Precisa de internet
**só na instalação** e nas atualizações; no dia a dia o sistema funciona sem internet.

O sistema é feito para **um único computador, o da portaria**. No modo padrão, nenhum outro
aparelho da rede (celular, tablet, outro computador) consegue abrir a tela.

## O que o computador precisa ter

- Windows 10 ou 11 de 64 bits, com a virtualização ligada (vem ligada na maioria dos computadores;
  se o Docker reclamar, ela é ativada na BIOS/UEFI do computador).
- Pelo menos 8 GB de memória RAM (funciona com 4 GB, mas fica lento).
- Uns 10 GB livres no disco.
- Um **pen drive ou HD externo** (ou uma pasta de rede) só para as cópias de segurança.

## 1. Instalar o Docker Desktop (uma vez só)

1. Baixe o **Docker Desktop para Windows** em https://www.docker.com/products/docker-desktop/ e instale
   com as opções padrão. Se ele pedir para instalar ou atualizar o **WSL 2**, aceite.
2. Reinicie o computador quando pedir.
3. Abra o Docker Desktop. Na primeira vez ele pede para aceitar os termos; pode pular o login
   (não precisa de conta).
4. Em **Settings (engrenagem) → General**, deixe marcado
   **"Start Docker Desktop when you sign in to your computer"**. Assim o sistema volta sozinho
   sempre que o computador for ligado.

> Licença: o Docker Desktop é gratuito para organizações com menos de 250 funcionários **e** menos
> de US$ 10 milhões de faturamento anual (termos da Docker, Inc., confira na página antes de instalar).
> Os demais componentes (PostgreSQL, Java, Spring Boot, Angular, Nginx) são de código aberto e não
> cobram licença. Isso não inclui os custos do computador, da energia, da internet e do suporte.

## 2. Copiar o sistema para o computador

Use uma **versão marcada** do repositório (tag, como `v1.0`, em **Releases/Tags** no GitHub) e anote
qual foi instalada. Se ainda não houver tag, anote o código da versão com `git rev-parse --short HEAD`.

- Com o Git: `git clone https://github.com/Murillo-Mb12/portaria.git C:\Portaria`
- Sem o Git: no GitHub, botão **Code → Download ZIP**, e extraia em `C:\Portaria`.

A pasta certa é a que tem o arquivo `docker-compose.yml` dentro.

## 3. Criar o arquivo `.env` (antes da primeira vez)

O `.env` guarda as senhas da instalação. Ele **não vai para o GitHub** e não deve ser enviado por
e-mail ou WhatsApp.

1. Na pasta `C:\Portaria`, copie o arquivo `.env.exemplo` e renomeie a cópia para `.env`
   (com o ponto no começo). Se usar o Bloco de Notas, salve com o tipo **Todos os arquivos (*.*)**,
   senão o Windows grava `.env.txt`.
2. Preencha os dois valores obrigatórios, que vêm **em branco** de propósito (sem eles o sistema não liga):
   ```
   DB_PASSWORD=uma-senha-longa-para-o-banco
   ADMIN_SENHA_INICIAL=uma-senha-provisoria-1
   ```

O sistema tem **três tipos de senha**, cada uma num lugar:

| Senha | Para que serve | Onde fica | Como trocar |
|---|---|---|---|
| `DB_PASSWORD` | A API conversar com o banco. Ninguém digita na tela. | Só no `.env` e dentro do banco | Vale a partir da primeira instalação. Para trocar depois, é preciso trocar no banco e no `.env` (peça à equipe técnica). |
| `ADMIN_SENHA_INICIAL` | Primeiro login do administrador numa instalação nova | Só no `.env` | Usada uma vez. O sistema exige a troca nesse primeiro login; depois, **apague a linha** do `.env`. |
| Senhas dos funcionários | Login de cada porteiro e administrador | No banco, só como hash BCrypt (ninguém consegue ler a senha) | Cada um em **Trocar minha senha**; se esquecer, o administrador define uma senha provisória em **Funcionários**. |

Guarde uma cópia do `.env` em local seguro da administração (envelope lacrado ou cofre de senhas).
Sem a `DB_PASSWORD`, uma cópia de segurança não consegue ser ligada em outro computador com a mesma configuração.

## 4. Ligar o sistema pela primeira vez

1. Abra a pasta `C:\Portaria` no Explorador de Arquivos, clique com o botão direito num espaço vazio e
   escolha **Abrir no Terminal** (no Windows 10: Shift + botão direito → **Abrir janela do PowerShell aqui**).
2. Digite e aperte Enter:
   ```
   docker compose up -d --build
   ```
3. Na primeira vez demora de 5 a 15 minutos (baixa e monta tudo).

### Como saber se está pronto

Confira os três pontos, nesta ordem:

1. **Contêineres:** `docker compose ps` precisa mostrar os três ligados, com o `portaria-frontend`
   e o `portaria-postgres` como **(healthy)**. O `frontend` só fica *healthy* quando a tela, a API e o
   banco respondem juntos (ele confere o endereço `/api/status` a cada 10 segundos). Depois de religar
   ou atualizar, essa marca pode levar até meio minuto para mudar: o item 2 abaixo é a conferência que vale.
2. **Situação:** no navegador, abra **http://localhost:4200/api/status**. Deve aparecer
   `{"banco":"PostgreSQL","status":"ok"}`. Se aparecer outro banco ou erro, **não use o sistema**.
3. **Registro da API:** `docker logs portaria-backend --tail 30` deve ter as linhas
   `Banco de dados em uso: PostgreSQL` e, só na instalação nova,
   `administrador 'admin' criado com senha provisória`.

Depois, abra **http://localhost:4200** e crie um atalho na área de trabalho para esse endereço.

> O sistema **se recusa a ligar** se, por engano, estiver usando o banco H2 em memória (que perderia
> tudo ao desligar). Nesse caso o registro da API mostra a mensagem `Esta instalação exige o PostgreSQL`.

## 5. Primeiro acesso

A instalação começa **vazia**: não há moradores, visitantes nem acessos de exemplo, e só existe o
usuário `admin`.

1. Entre com o usuário `admin` e a senha do `ADMIN_SENHA_INICIAL`.
2. O sistema abre direto a tela **Defina a sua senha**. Até trocar, nenhuma outra tela funciona.
   A senha nova precisa ter **pelo menos 8 caracteres, com letras e números**.
3. Apague a linha `ADMIN_SENHA_INICIAL` do `.env`.
4. Em **Funcionários**, cadastre cada porteiro e pelo menos mais um administrador, cada um com uma
   **senha provisória**. Entregue a senha provisória pessoalmente. No primeiro login, cada pessoa é
   obrigada a definir a própria senha. Na lista de **Funcionários**, quem ainda não fez esse primeiro acesso aparece com a
   marca **Aguardando primeiro acesso**.

## 6. Conferir o funcionamento antes de usar de verdade

Faça esta lista **antes de cadastrar dados reais**, usando nomes de teste (por exemplo, "TESTE Maria"):

- [ ] Login do administrador e de um porteiro (cada um com troca da senha provisória)
- [ ] Porteiro tenta abrir **Funcionários** e o sistema recusa
- [ ] Cadastro de um morador e de um visitante vinculado a ele
- [ ] Cadastro de um veículo vinculado ao visitante
- [ ] Entrada da visita **com** veículo e saída
- [ ] Entrada da visita **sem** veículo e saída
- [ ] Registro de **doação**, com os itens
- [ ] Tentar registrar a entrada de quem já está entre as **pessoas presentes**: o sistema recusa
- [ ] **Relatório** do dia, impressão e **Baixar planilha**
- [ ] **Sair** e conferir que voltar pelo navegador não reabre o sistema

Como os registros de acesso não podem ser apagados pela tela, ao terminar a conferência
**zere o banco** (só agora, enquanto não há dados reais):

```
docker compose down -v
docker compose up -d
```

O `-v` apaga o banco inteiro. O sistema volta como instalação nova: repita o **Primeiro acesso**
(com o `ADMIN_SENHA_INICIAL` de novo no `.env`).

## Segurança no dia a dia

O computador da portaria é **um só, usado por vários porteiros** em turnos. Por isso:

- Cada porteiro tem o **próprio usuário e senha**; não compartilhem senhas nem entrem com o usuário
  de outro. O sistema guarda **qual funcionário registrou cada entrada e cada saída** (nome e número
  interno da conta), e isso só tem valor se cada um usar o próprio login.
- **Na troca de turno, clique em Sair** antes de passar o computador. Se alguém esquecer, a sessão
  termina sozinha depois de **30 minutos sem uso** (a atualização automática da lista de pessoas
  presentes não conta como uso) e, em qualquer caso, **12 horas** depois do login.
- O login fica guardado só na aba do navegador: fechar a aba ou o navegador encerra a sessão naquele
  computador.
- Não deixem o navegador **salvar a senha** ("Salvar senha?" → **Nunca**).
- **5 senhas erradas** seguidas bloqueiam aquele usuário por **15 minutos**.
- Esqueceu a senha? O administrador define uma senha provisória em **Funcionários**; a pessoa troca
  no próximo login.

## Cópias de segurança (backup)

O banco fica num volume do Docker **dentro deste computador**. Isso protege contra desligar e
religar, mas **não** protege contra defeito no disco, furto, incêndio ou vírus. Por isso a cópia
automática vai para **fora** do computador.

### Ligar a cópia automática (uma vez só)

Com o pen drive/HD externo conectado (no exemplo, letra `E:`), no terminal da pasta `C:\Portaria`:

```
powershell -ExecutionPolicy Bypass -File scripts\agendar-backup.ps1 -Destino "E:\BackupPortaria" -Hora "23:00"
```

Todo dia, no horário escolhido, o Windows roda `scripts\backup.ps1`, que:

1. faz a cópia completa do banco (`pg_dump`, compactada);
2. confere se a cópia pode ser lida;
3. guarda uma via em `C:\Portaria-backups` e outra no destino externo;
4. apaga as cópias com mais de **30 dias** (prazo de guarda; mude com `-Dias`).

Se o computador estiver desligado no horário, a cópia roda assim que ele for ligado. Como o próprio
sistema, a tarefa roda com o usuário do Windows **logado**. Deixe o pen drive/HD sempre na mesma
letra (`E:` no exemplo): se o Windows mudar a letra, a cópia externa falha e o `backup.log` mostra **ERRO**.
O resultado de cada dia fica em `C:\Portaria-backups\backup.log` (linhas **OK** ou **ERRO**):
a administração deve olhar esse arquivo **toda semana**.

Cuidados com as cópias (elas têm CPF e dados de moradores e visitantes):

- O pen drive/HD fica **guardado com a administração**, não na portaria.
- Se o Windows for Pro, proteja o pen drive com **BitLocker To Go** (botão direito no pen drive →
  Ativar BitLocker) e guarde a senha junto com a cópia do `.env`. Sem isso, a cópia não é criptografada.
- Uma pasta de rede também serve como destino (`-Destino "\\servidor\backup\portaria"`), desde que
  só a administração tenha acesso a ela.

Fazer uma cópia na hora (por exemplo, antes de atualizar):

```
powershell -ExecutionPolicy Bypass -File scripts\backup.ps1 -Destino "E:\BackupPortaria"
```

### Testar a restauração (uma vez por mês)

Ter a cópia não basta: é preciso saber que ela **restaura**. O teste abaixo restaura a cópia num
banco **separado e temporário**, mostra quantos registros vieram e apaga o banco de teste, sem mexer
no sistema em uso:

```
powershell -ExecutionPolicy Bypass -File scripts\restaurar.ps1 -Arquivo "E:\BackupPortaria\portaria_AAAA-MM-DD_HHMM.dump" -Teste
```

Compare os números com o que a tela mostra (moradores, visitantes) e anote a data do teste.

### Restaurar de verdade

Isto **substitui** todos os dados atuais pelos da cópia (pede para digitar RESTAURAR):

```
powershell -ExecutionPolicy Bypass -File scripts\restaurar.ps1 -Arquivo "E:\BackupPortaria\portaria_AAAA-MM-DD_HHMM.dump"
```

Os funcionários e as senhas deles fazem parte do banco: voltam junto com a cópia.

## Se o computador da portaria parar

1. Separe outro computador que atenda aos requisitos do início deste guia.
2. Siga os passos **1 a 4** (Docker, cópia do sistema na **mesma versão**, `.env` com a mesma
   `DB_PASSWORD` guardada pela administração, `docker compose up -d --build`).
3. Restaure a cópia mais recente do pen drive/HD (**Restaurar de verdade**, acima).
4. Confira **Como saber se está pronto** e faça um login de teste.

Enquanto o sistema estiver fora do ar, a portaria registra as entradas e saídas **em papel**
(nome, documento, objetivo, horário e porteiro) e as lança no sistema quando ele voltar.
Os dados perdidos ficam limitados ao que foi registrado depois da última cópia (até 1 dia).

## Atualizar o sistema

1. **Cópia antes de tudo:** rode o `backup.ps1` na hora (acima) e anote o nome do arquivo gerado.
2. Anote a versão atual (com o Git: `git describe --tags --always`).
3. Pegue a versão nova: `git fetch --tags` e `git checkout vX.Y` (ou baixe o ZIP da versão nova e
   substitua os arquivos, **mantendo o `.env`**).
4. Ligue: `docker compose up -d --build`. Se a versão nova mudar o banco, as migrações (Flyway)
   rodam sozinhas na primeira vez; os dados continuam.
5. Confira **Como saber se está pronto** e veja no registro da API as linhas `Migrating schema`
   e `Successfully applied`, sem erros.
6. Refaça rapidamente a lista da seção 6 (sem precisar zerar nada): login, uma entrada e uma saída
   de teste, relatório.

### Voltar à versão anterior (se a atualização der errado)

```
docker compose down
powershell -ExecutionPolicy Bypass -File scripts\restaurar.ps1 -Arquivo "<cópia do passo 1>" -NaoLigar
git checkout <versão anotada no passo 2>
docker compose up -d --build
```

A restauração com `-NaoLigar` devolve o banco ao estado de antes da atualização e deixa a API
desligada, para a versão antiga ligar em seguida. Registros feitos **depois** da atualização se
perdem: lance-os de novo a partir do papel.

## Registros (logs) do sistema

Cada contêiner guarda o próprio registro, com limite de **5 arquivos de 10 MB** (os mais antigos são
apagados sozinhos). Os registros ficam só neste computador e só quem usa a conta do Windows da
portaria consegue lê-los. Eles **nunca** têm senhas nem tokens; os eventos de segurança têm o
usuário digitado e o endereço do aparelho.

| Para ver... | Comando |
|---|---|
| Situação dos contêineres | `docker compose ps` |
| Eventos de segurança (logins, senhas erradas, bloqueios, trocas de senha) | `docker compose logs backend \| findstr SEGURANCA` |
| Erros da API | `docker logs portaria-backend --tail 50` |
| Erros da tela (Nginx) | `docker logs portaria-frontend --tail 50` |
| Erros do banco | `docker logs portaria-postgres --tail 50` |

Ao pedir ajuda, **não envie o registro inteiro**: copie só as linhas do erro e confira que não há
nomes ou CPF de moradores e visitantes nelas.

> **Nunca use `docker compose down -v` com o sistema em uso**: o `-v` apaga o banco de dados com
> todos os registros. Ele só aparece neste guia na conferência inicial, antes dos dados reais.

## Problemas comuns

- **"docker não é reconhecido"** ou **"failed to connect to the docker API"**: o Docker Desktop está
  fechado. Abra o Docker Desktop, espere o ícone da baleia ficar verde ("Engine running") e tente de novo.
- **"Defina DB_PASSWORD no arquivo .env"**: falta o `.env` ou a linha `DB_PASSWORD` (seção 3).
- **A API não liga** (`portaria-backend` reiniciando sem parar): veja `docker logs portaria-backend --tail 50`.
  - `Defina ADMIN_SENHA_INICIAL`: instalação nova sem a senha provisória no `.env`.
  - `password authentication failed`: a `DB_PASSWORD` do `.env` não é a mesma de quando o banco foi
    criado. Use a senha original (guardada pela administração).
  - `exige o PostgreSQL`: a configuração do `docker-compose.yml` foi alterada; volte ao arquivo original.
- **O banco não liga** (`portaria-postgres` sem *healthy*): `docker logs portaria-postgres --tail 50`;
  disco cheio é a causa mais comum.
- **A tela abre, mas aparece "Sem conexão com o servidor"**: a API ainda está ligando (espere
  1 minuto) ou parou; veja os logs da API.
- **A porta 4200 já está em uso**: acrescente no `.env` a linha `PORTA_WEB=8081` e rode
  `docker compose up -d`; o endereço passa a ser `http://localhost:8081`.
- **Horários errados**: confira a data e a hora do Windows (o sistema já usa o horário de Brasília).

## Dados pessoais (LGPD)

O que o sistema guarda, por quê e quem vê:

| Dado | Por que é necessário | Quem vê |
|---|---|---|
| Moradores: nome, ala/quarto, CPF | Saber quem recebe a visita; o CPF diferencia moradores com o mesmo nome | Porteiros e administradores |
| Visitantes: nome, CPF, telefone, vínculo | Identificar quem entra e checar o vínculo com o morador; o CPF impede cadastro duplicado da mesma pessoa; o telefone permite contato com o visitante | Porteiros e administradores |
| Veículos: placa, modelo, cor, pessoas vinculadas | Controlar a entrada de veículos | Porteiros e administradores |
| Acessos: quem, quando, objetivo, itens doados, funcionário que registrou | Histórico de entradas e saídas e conferência das doações | Porteiros e administradores |
| Funcionários: nome, usuário, perfil (senha só como hash) | Login e autoria dos registros | Só administradores |
| Registros de segurança: usuário digitado, endereço do aparelho, data e hora | Investigar tentativas de acesso indevido | Quem usa a conta do Windows da portaria |

Pontos que a **administração do Lar** precisa decidir (o sistema ainda não faz isso sozinho):

- **CPF do visitante:** hoje é obrigatório. Se o Lar preferir outro documento (RG), é uma mudança
  pequena no sistema; nas doações e nas outras finalidades o CPF já é opcional.
- **Prazo de guarda:** ainda não definido. A administração precisa decidir por quanto tempo o
  histórico de acessos e os cadastros de quem deixou de frequentar o Lar ficam guardados. O sistema
  **não apaga** registros antigos sozinho; a exclusão ou anonimização automática fica para uma versão futura.
- **Descarte:** cópias de segurança vencidas são apagadas pelo próprio `backup.ps1` (30 dias);
  pen drives e discos que deixarem de ser usados devem ser formatados antes do descarte.

## Se um dia for usar tablet ou celular

**Isto não faz parte da instalação padrão** e não foi testado na rede do Lar. Hoje o sistema fica
fechado no computador da portaria. Antes de liberar outros aparelhos, a equipe técnica precisa revisar:
autenticação nos aparelhos, sessão, rede, certificado, privacidade e suporte. Se for decidido liberar:

1. Defina **quais aparelhos** vão usar o sistema e mantenha essa lista com a administração.
2. Deixe o IP do computador **fixo** (reserva de DHCP no roteador). Descubra o IP com `ipconfig`
   (**Endereço IPv4**, algo como `192.168.1.17`).
3. Acrescente no `.env` (as três linhas andam juntas: sem HTTPS, senhas e dados passariam abertos pela rede):
   ```
   ACESSO_WEB=0.0.0.0
   USAR_HTTPS=sim
   ENDERECOS=192.168.1.17
   ```
4. Rode `docker compose up -d`. O endereço passa a ser **https://IP-DO-COMPUTADOR:4200**.
5. **Firewall do Windows:** libere a porta 4200 só para a rede **privada** do Lar (nunca para redes
   públicas). Se possível, restrinja aos endereços dos aparelhos autorizados.
6. Na primeira vez nesse modo, o sistema cria um **certificado próprio do Lar**. Cada aparelho precisa
   instalá-lo **uma vez** (abaixo); até lá, o navegador mostra o aviso "conexão não particular".

Validade dos certificados: o certificado do Lar (o que os aparelhos instalam) vale **10 anos**; o do
servidor vale cerca de **2 anos e 3 meses** e é refeito sozinho quando faltam menos de 30 dias, sempre
que o sistema é religado. Se o IP mudar, troque o `ENDERECOS` no `.env` e rode `docker compose up -d`;
os aparelhos **não** precisam instalar nada de novo.

### Instalar o certificado do Lar nos aparelhos

O arquivo fica em **https://ENDERECO:4200/certificado-lar.crt**. Para baixá-lo antes de instalar,
o navegador vai mostrar o aviso: clique em **Avançado → Continuar** só para essa página.

**No computador da portaria (Windows):**
1. Abra `https://localhost:4200/certificado-lar.crt` e salve o arquivo.
2. Dê dois cliques no arquivo → **Instalar Certificado** → **Máquina Local** → Avançar.
3. Escolha **Colocar todos os certificados no repositório a seguir** → **Procurar** →
   **Autoridades de Certificação Raiz Confiáveis** → OK → Avançar → Concluir.
4. Feche e abra o navegador de novo.

**No tablet/celular Android:**
1. Abra `https://IP-DO-COMPUTADOR:4200/certificado-lar.crt` e baixe o arquivo.
2. **Configurações → Segurança → Mais configurações de segurança → Instalar do armazenamento**
   (o nome muda um pouco conforme o aparelho) → **Certificado CA** → escolha `certificado-lar.crt`.

**No iPhone/iPad:**
1. Abra `https://IP-DO-COMPUTADOR:4200/certificado-lar.crt` no **Safari** e permita o download.
2. **Ajustes → Perfil Baixado → Instalar**.
3. **Ajustes → Geral → Sobre → Ajustes de Confiança de Certificados** → ative o "Portaria LSVP".

> **Nunca** compartilhe a pasta de certificados do Docker: só o arquivo `certificado-lar.crt`
> (que é público) deve ir para os aparelhos.
>
> **Voltar ao modo só do computador:** apague as três linhas do `.env` e rode `docker compose up -d`.
