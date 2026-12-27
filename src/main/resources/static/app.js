'use strict';
const q = (id) => document.getElementById(id);
async function request(path, method = 'GET', body) {
  const options = { method, headers: {}, credentials: 'same-origin' };
  if (method !== 'GET') {
    const t = await fetch('/api/auth/csrf', { credentials: 'same-origin' });
    if (!t.ok) throw Error('Не удалось получить токен сессии');
    const csrf = await t.json();
    options.headers[csrf.header] = csrf.token;
  }
  if (body !== undefined) {
    options.headers['Content-Type'] = 'application/json';
    options.body = JSON.stringify(body);
  }
  const r = await fetch(path, options);
  if (!r.ok) throw Error(r.status === 401 ? 'Требуется вход или неверный пароль.' : 'Ошибка запроса: ' + r.status);
  return r.status === 204 ? null : r.json();
}
function rows(element, values) {
  element.replaceChildren(...values.map(row => {
    const tr = document.createElement('tr');
    row.forEach(value => {const cell = document.createElement('td'); cell.textContent = value; tr.append(cell);});
    return tr;
  }));
}
async function refresh() {
  const [stats, matches] = await Promise.all([request('/api/stats/overview'), request('/api/matches?size=10')]);
  q('totals').replaceChildren(...[['Матчи', stats.matches], ['Игроки', stats.players], ['Участия', stats.participants]].map(([label,v]) => {
    const span = document.createElement('span'); span.textContent = label + ': ' + v; return span;
  }));
  rows(q('heroes'), stats.mostPlayedHeroes.map(h=>[h.name,h.played,h.victories,(100*h.victories/h.played).toFixed(1)+'%']));
  rows(q('matches'), matches.content.map(m=>[m.matchId,new Date(m.startedAt).toLocaleString('ru-RU'),Math.floor(m.durationS/60)+':'+String(m.durationS%60).padStart(2,'0'),m.winningTeam]));
  q('dashboard').hidden=false; q('login').hidden=true; q('status').textContent='';
}
q('login').addEventListener('submit',async e=>{e.preventDefault();const f=e.currentTarget;
  try {await request('/api/auth/login','POST',{email:f.email.value,password:f.password.value});f.password.value='';await refresh();}
  catch(err){q('status').textContent=err.message;}});
q('refresh').onclick=()=>refresh().catch(e=>{q('status').textContent=e.message;});
q('logout').onclick=async()=>{try{await request('/api/auth/logout','POST'); q('dashboard').hidden=true; q('login').hidden=false; q('status').textContent='Вы вышли.';}catch(e){q('status').textContent=e.message;}};
request('/api/auth/me').then(refresh).catch(()=>{});
