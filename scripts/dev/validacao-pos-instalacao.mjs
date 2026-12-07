// Validação pós-instalação: percorre os fluxos essenciais pela mesma porta que o navegador usa (nginx -> API -> banco).
// Uso (só numa instalação NOVA e de teste, antes dos dados reais; cria registros de teste):
//   node scripts/dev/validacao-pos-instalacao.mjs .env
// ATENÇÃO: define senhas de teste conhecidas (AdminDoLar2026, PorteiroLar26). Depois de rodar, zere o banco
// (docker compose down -v) antes de cadastrar dados reais, como no INSTALACAO-LAR.md, seção 6.
import fs from 'node:fs';

const env = Object.fromEntries(fs.readFileSync(process.argv[2], 'utf8').trim().split(/\r?\n/).map((l) => l.split(/=(.*)/s).slice(0, 2)));
const BASE = 'http://127.0.0.1:4200/api';
const resultados = [];
let falhas = 0;

async function chamar(metodo, caminho, { token, corpo } = {}) {
  const r = await fetch(BASE + caminho, {
    method: metodo,
    headers: { 'Content-Type': 'application/json', ...(token ? { Authorization: `Bearer ${token}` } : {}) },
    body: corpo ? JSON.stringify(corpo) : undefined,
  });
  const texto = await r.text();
  let json = null;
  try { json = texto ? JSON.parse(texto) : null; } catch { /* corpo não JSON */ }
  return { status: r.status, json };
}
function conferir(fluxo, ok, detalhe = '') {
  resultados.push(`${ok ? 'OK   ' : 'FALHA'} ${fluxo}${detalhe ? ' - ' + detalhe : ''}`);
  if (!ok) falhas++;
}
const esperar = (ms) => new Promise((r) => setTimeout(r, ms));

// 1. Situação e acesso sem login
let r = await chamar('GET', '/status');
conferir('Status responde e usa PostgreSQL', r.status === 200 && r.json.banco === 'PostgreSQL', JSON.stringify(r.json));
r = await chamar('GET', '/acessos/presentes');
conferir('Sem login a API recusa (401)', r.status === 401);

// 2. Primeiro acesso do administrador
r = await chamar('POST', '/login', { corpo: { usuario: 'admin', senha: env.ADMIN_SENHA_INICIAL } });
conferir('Login do administrador com a senha provisória', r.status === 200 && r.json.trocarSenha === true);
let admin = r.json.token;
r = await chamar('GET', '/moradores', { token: admin });
conferir('Senha provisória bloqueia as telas até a troca (403)', r.status === 403, r.json?.erro);
r = await chamar('POST', '/senha', { token: admin, corpo: { senhaAtual: env.ADMIN_SENHA_INICIAL, novaSenha: 'AdminDoLar2026' } });
conferir('Administrador troca a senha provisória', r.status === 200 && r.json.trocarSenha === false);
admin = r.json.token;
r = await chamar('POST', '/login', { corpo: { usuario: 'admin', senha: env.ADMIN_SENHA_INICIAL } });
conferir('Senha provisória deixa de funcionar depois da troca', r.status === 401);

// 3. Cadastro do porteiro e primeiro acesso dele
r = await chamar('POST', '/funcionarios', { token: admin, corpo: { nome: 'Porteiro de Teste', usuario: 'porteiro.teste', senha: 'Provisoria1', perfil: 'PORTEIRO' } });
conferir('Administrador cadastra porteiro', r.status === 201);
r = await chamar('POST', '/login', { corpo: { usuario: 'porteiro.teste', senha: 'Provisoria1' } });
conferir('Porteiro entra com senha provisória e precisa trocar', r.status === 200 && r.json.trocarSenha === true);
r = await chamar('POST', '/senha', { token: r.json.token, corpo: { senhaAtual: 'Provisoria1', novaSenha: 'PorteiroLar26' } });
const porteiro = r.json.token;
conferir('Porteiro define a própria senha', r.status === 200);
r = await chamar('GET', '/funcionarios', { token: porteiro });
conferir('Porteiro não acessa a tela de funcionários (403)', r.status === 403);

// 4. Cadastros
r = await chamar('POST', '/moradores', { token: porteiro, corpo: { nome: 'Moradora de Teste', unidade: 'Ala A - Quarto 1', cpf: '529.982.247-25' } });
conferir('Cadastro de morador', r.status === 201);
const morador = r.json.id;
r = await chamar('POST', '/visitantes', { token: porteiro, corpo: { nome: 'Visitante de Teste', documento: '111.444.777-35', telefone: '(15) 99999-0000', vinculo: 'FAMILIAR', moradorIds: [morador] } });
conferir('Cadastro de visitante vinculado ao morador', r.status === 201);
const visitante = r.json.id;
r = await chamar('POST', '/veiculos', { token: porteiro, corpo: { placa: 'TST1A23', marca: 'Fiat', modelo: 'Uno', cor: 'Prata', tipo: 'VISITANTE', responsavel: null, pessoaIds: [visitante] } });
conferir('Cadastro de veículo vinculado ao visitante', r.status === 201);
const veiculo = r.json.id;

// 5. Entradas e saídas
r = await chamar('POST', '/acessos/entrada', { token: porteiro, corpo: { objetivo: 'VISITA', visitanteId: visitante, moradorId: morador, veiculoId: veiculo } });
conferir('Entrada de visita com veículo', r.status === 201 && r.json.entradaPor === 'Porteiro de Teste');
const comVeiculo = r.json.id;
r = await chamar('POST', '/acessos/entrada', { token: porteiro, corpo: { objetivo: 'VISITA', visitanteId: visitante, moradorId: morador } });
conferir('Bloqueio de duplicidade: mesma pessoa não entra duas vezes (409)', r.status === 409, r.json?.erro);
r = await chamar('PUT', `/acessos/${comVeiculo}/saida`, { token: porteiro });
conferir('Saída da visita com veículo', r.status === 200 && r.json.saidaPor === 'Porteiro de Teste');
r = await chamar('POST', '/acessos/entrada', { token: porteiro, corpo: { objetivo: 'VISITA', visitanteId: visitante, moradorId: morador } });
conferir('Entrada de visita sem veículo', r.status === 201);
const semVeiculo = r.json.id;
r = await chamar('PUT', `/acessos/${semVeiculo}/saida`, { token: porteiro });
conferir('Saída da visita sem veículo', r.status === 200);
r = await chamar('POST', '/acessos/entrada', { token: porteiro, corpo: { objetivo: 'DOACAO', nome: 'Doador de Teste', documento: '123.456.789-09', descricao: '5 cestas básicas' } });
conferir('Registro de doação (itens informados)', r.status === 201);
const doacao = r.json.id;
r = await chamar('POST', '/acessos/entrada', { token: porteiro, corpo: { objetivo: 'DOACAO', nome: 'Sem itens' } });
conferir('Doação sem a descrição dos itens é recusada (400)', r.status === 400);
r = await chamar('GET', '/acessos/presentes', { token: porteiro });
conferir('Pessoas presentes: só a doação em aberto', r.status === 200 && r.json.length === 1 && r.json[0].id === doacao);

// 6. Relatório e consulta (a exportação .csv é gerada no navegador a partir desta mesma lista)
const hoje = new Date().toLocaleDateString('sv-SE', { timeZone: 'America/Sao_Paulo' });
r = await chamar('GET', `/acessos?de=${hoje}&ate=${hoje}`, { token: porteiro });
conferir('Relatório do dia traz os 3 acessos registrados', r.status === 200 && r.json.length === 3);
r = await chamar('GET', '/acessos?busca=porteiro%20de%20teste', { token: admin });
conferir('Consulta encontra os registros pelo nome do porteiro', r.status === 200 && r.json.length === 3);

// 7. Logout
r = await chamar('POST', '/logout', { token: porteiro });
await esperar(100);
r = await chamar('GET', '/acessos/presentes', { token: porteiro });
conferir('Depois de sair, o token do porteiro não vale mais (401)', r.status === 401);

console.log(resultados.join('\n'));
console.log(`\n${resultados.length - falhas} de ${resultados.length} verificações OK`);
process.exit(falhas ? 1 : 0);
