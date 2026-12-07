// Uso: SENHA_ADMIN=... node scripts/dev/medir-desempenho.mjs  (instalação de TESTE: cria e encerra 20 registros de doação)
// Mede o tempo de resposta (navegador -> nginx -> API -> PostgreSQL) das operações do dia a dia.
const BASE = 'http://127.0.0.1:4200/api';
const esperar = (ms) => new Promise((r) => setTimeout(r, ms));
let token = '';

async function tempo(metodo, caminho, corpo) {
  const t0 = performance.now();
  const r = await fetch(BASE + caminho, {
    method: metodo,
    headers: { 'Content-Type': 'application/json', ...(token ? { Authorization: `Bearer ${token}` } : {}) },
    body: corpo ? JSON.stringify(corpo) : undefined,
  });
  const texto = await r.text();
  const ms = performance.now() - t0;
  if (r.status >= 400) throw new Error(`${metodo} ${caminho}: ${r.status} ${texto.slice(0, 120)}`);
  return { ms, json: texto ? JSON.parse(texto) : null };
}
function resumo(nome, tempos, extra = '') {
  const o = [...tempos].sort((a, b) => a - b);
  const p = (q) => o[Math.min(o.length - 1, Math.ceil(q * o.length) - 1)];
  console.log(`${nome.padEnd(46)} n=${String(o.length).padStart(2)}  mediana=${p(0.5).toFixed(0).padStart(4)} ms  p95=${p(0.95).toFixed(0).padStart(4)} ms  máx=${o.at(-1).toFixed(0).padStart(4)} ms ${extra}`);
}
async function medir(nome, n, fn) {
  const tempos = [];
  let extra = '';
  for (let i = 0; i < n; i++) {
    const r = await fn(i);
    tempos.push(r.ms);
    if (Array.isArray(r.json)) extra = `(${r.json.length} registros)`;
    await esperar(120); // respeita o limite do nginx (20 chamadas/s)
  }
  resumo(nome, tempos, extra);
}

const hoje = new Date().toLocaleDateString('sv-SE', { timeZone: 'America/Sao_Paulo' });
const mes = new Date(Date.now() - 30 * 86400000).toLocaleDateString('sv-SE', { timeZone: 'America/Sao_Paulo' });

const logins = [];
for (let i = 0; i < 5; i++) {
  token = '';
  const r = await tempo('POST', '/login', { usuario: 'admin', senha: process.env.SENHA_ADMIN });
  logins.push(r.ms);
  token = r.json.token;
  await esperar(7000); // limite de login do nginx: 10 por minuto
}
resumo('Login (BCrypt)', logins);

await tempo('GET', '/acessos/presentes'); // aquece
await medir('Pessoas presentes (tela de Entrada e saída)', 30, () => tempo('GET', '/acessos/presentes'));
await medir('Movimento do dia', 30, () => tempo('GET', `/acessos?de=${hoje}&ate=${hoje}`));
await medir('Relatório dos últimos 30 dias', 30, () => tempo('GET', `/acessos?de=${mes}&ate=${hoje}`));
await medir('Consulta por nome em todo o histórico', 30, (i) => tempo('GET', `/acessos?busca=visitante%20${1000 + i}`));
await medir('Lista de visitantes', 30, () => tempo('GET', '/visitantes'));
const ids = [];
await medir('Registrar entrada (doação)', 20, async (i) => {
  const r = await tempo('POST', '/acessos/entrada', { objetivo: 'DOACAO', nome: `Medição ${i}`, descricao: 'Itens da medição' });
  ids.push(r.json.id);
  return r;
});
await medir('Registrar saída', 20, (i) => tempo('PUT', `/acessos/${ids[i]}/saida`));
