'use strict';
const byId = id => document.getElementById(id);
const modal = byId('modal');
const editor = byId('editor');
let admin = false;
let matches = [];
let matchPage = 0;
let heroPage = 0;
let search = '';
let currentHero;
let version = 0;

function element(tag, text, cls) {
  const el = document.createElement(tag);
  if (text != null) el.textContent = text;
  if (cls) el.className = cls;
  return el;
}

function action(fn) {
  return async e => {
    e.preventDefault();
    const button = e.submitter || e.currentTarget;
    button.disabled = true;
    byId('status').textContent = byId('loginError').textContent = byId('error').textContent = '';
    try {
      await fn();
    } catch (error) {
      const field = modal.open ? 'error' : byId('app').hidden ? 'loginError' : 'status';
      byId(field).textContent = error.message;
    } finally {
      button.disabled = false;
    }
  };
}

function button(label, fn, cls) {
  const btn = element('button', label, cls);
  btn.onclick = action(fn);
  return btn;
}

function row(table, cells) {
  const tr = table.insertRow();
  for (const value of cells) {
    const td = tr.insertCell();
    td.append(value);
  }
}

function signedOut() {
  version++;
  modal.close();
  admin = false;
  byId('gate').hidden = false;
  byId('app').hidden = true;
  for (const id of ['history','catalog','top','teams','events','match','heroPages','matchPages']) {
    byId(id).replaceChildren();
  }
  byId('totals').textContent = '';
  byId('hint').hidden = byId('add').hidden = true;
  matches = [];
  currentHero = null;
  editor.reset();
  byId('term').value = search = '';
  matchPage = heroPage = 0;
}

async function request(path, method = 'GET', body) {
  const headers = {};
  if (method !== 'GET') {
    const token = await fetch('/api/auth/csrf');
    if (!token.ok) throw Error('Не удалось получить токен сессии.');
    const csrf = await token.json();
    headers[csrf.header] = csrf.token;
  }
  if (body) headers['Content-Type'] = 'application/json';
  const response = await fetch('/api/' + path, { method, headers, body: JSON.stringify(body) });
  const code = response.status;
  const log = byId('history');
  log.prepend(element('code', code + '  ' + method + ' /api/' + path));
  if (log.childElementCount > 15) log.lastChild.remove();
  if (code === 401 && path === 'auth/me') throw Error('Требуется вход.');
  if (code === 401 && path !== 'auth/login') {
    signedOut();
    throw Error('Войдите снова.');
  }
  if (!response.ok) {
    const conflict = method === 'DELETE' ? 'Герой связан с матчем или способностью.' : 'Проверьте ID и связи записи.';
    throw Error(({400:'Проверьте поля.', 401:'Неверная почта или пароль.', 403:'Недостаточно прав или сессия истекла.',
      404:'Запись не найдена.', 409:conflict})[code] || 'Ошибка сервера ' + code);
  }
  return code === 204 ? null : response.json();
}

function pages(id, page, load) {
  const box = byId(id);
  box.replaceChildren();
  if (page.totalPages < 2) return;
  const back = button('←', () => load(page.page - 1));
  const next = button('→', () => load(page.page + 1));
  back.disabled = page.page === 0;
  next.disabled = page.page + 1 >= page.totalPages;
  box.append(back, '  ' + (page.page + 1) + ' / ' + page.totalPages + '  ', next);
}

function clock(seconds) {
  const n = Math.abs(seconds);
  return (seconds < 0 ? '−' : '') + Math.floor(n / 60) + ':' + String(n % 60).padStart(2, '0');
}

function popup(title, mode) {
  byId('title').textContent = title;
  byId('error').textContent = '';
  for (const id of ['editor','events','confirm']) byId(id).hidden = id !== mode;
  modal.showModal();
}

async function timeline(player) {
  const ticket = version;
  const events = await request('stats/participants/' + player.participantId + '/events');
  if (ticket !== version) return;
  const box = byId('events');
  box.replaceChildren();
  for (const event of events) {
    const line = element('div');
    line.append(element('b', clock(event.seconds)), element('span', event.type === 'purchase' ? 'Покупка' : 'Улучшение'), event.name);
    box.append(line);
  }
  if (!events.length) box.textContent = 'Событий пока нет.';
  popup(player.hero + ' · ' + (player.player || 'Игрок'), 'events');
}

async function scoreboard() {
  const ticket = ++version;
  const container = byId('teams');
  container.replaceChildren();
  byId('hint').hidden = true;
  const match = matches[byId('match').selectedIndex];
  if (!match) return;
  const roster = await request('stats/matches/' + match.matchId);
  if (ticket !== version) return;
  byId('hint').hidden = !roster.length;
  for (const team of [0,1]) {
    const panel = element('article', null, 'panel team' + team);
    const heading = element('h2', team ? 'Сапфир' : 'Янтарь');
    if (team === match.winningTeam) heading.append(element('small', 'Победа'));
    const table = element('table');
    const header = table.createTHead().insertRow();
    for (const label of ['Герой / игрок','У / С / П','Души']) header.append(element('th', label));
    const players = table.createTBody();
    for (const p of roster.filter(p => p.team === team)) {
      const name = button(p.hero, () => timeline(p), 'player');
      name.append(element('span', p.player || 'Без имени'));
      row(players, [name, [p.kills,p.deaths,p.assists].join(' / '), p.netWorth.toLocaleString('ru-RU')]);
    }
    panel.append(heading, table);
    container.append(panel);
  }
}

async function showMatches(page = 0) {
  const ticket = ++version;
  const [stats, data] = await Promise.all([request('stats/overview'), request('matches?size=20&page=' + page)]);
  if (ticket !== version) return;
  matchPage = data.page;
  matches = data.content;
  const select = byId('match');
  const previous = select.value;
  select.replaceChildren();
  for (const m of matches) {
    const date = new Date(m.startedAt).toLocaleDateString('ru-RU');
    const demo = m.matchId === 600000000000001 ? 'Демо · ' : '';
    select.add(new Option(demo + date + ' · ' + clock(m.durationS) + ' · #' + m.matchId, m.matchId));
  }
  if (matches.some(m => String(m.matchId) === previous)) select.value = previous;
  select.disabled = !matches.length;
  if (!matches.length) select.add(new Option('Матчей пока нет'));
  pages('matchPages', data, showMatches);
  byId('totals').textContent = 'Матчей: ' + stats.matches + '   /   Игроков: ' + stats.players + '   /   Участий: ' + stats.participants;
  byId('top').replaceChildren();
  for (const h of stats.mostPlayedHeroes) {
    row(byId('top'), [h.name, h.played, h.victories, (100 * h.victories / h.played).toFixed(1) + '%']);
  }
  await scoreboard();
}

async function editHero(id) {
  const ticket = version;
  const hero = id ? await request('heroes/' + id) : {};
  if (ticket !== version || !admin) return;
  currentHero = hero;
  for (const input of editor.querySelectorAll('input')) input.value = currentHero[input.name] ?? '';
  editor.elements.heroId.readOnly = !!id;
  popup(id ? 'Изменить героя' : 'Новый герой', 'editor');
  editor.elements[id ? 'name' : 'heroId'].focus();
}

async function showHeroes(page = 0) {
  const ticket = ++version;
  const path = search ? 'heroes/search?name=' + encodeURIComponent(search) + '&' : 'heroes?';
  const data = await request(path + 'size=12&page=' + page);
  if (ticket !== version) return;
  if (page && !data.content.length) return showHeroes(page - 1);
  heroPage = page;
  const table = byId('catalog');
  table.replaceChildren();
  for (const hero of data.content) {
    const tools = element('div', null, 'tools');
    if (admin) {
      tools.append(button('Изменить', () => editHero(hero.heroId)), button('Удалить', () => {
        currentHero = hero;
        popup('Удалить ' + hero.name + '?', 'confirm');
      }, 'danger'));
    }
    row(table, [hero.name, String(hero.heroId), hero.className, tools]);
  }
  if (!data.content.length) row(table, ['Ничего не найдено']);
  pages('heroPages', data, showHeroes);
}

function switchTab(heroes) {
  byId('heroes').hidden = !heroes;
  byId('matches').hidden = heroes;
  byId('heroesTab').classList.toggle('active', heroes);
  byId('matchesTab').classList.toggle('active', !heroes);
  return heroes ? showHeroes(heroPage) : showMatches(matchPage);
}

function enter(user) {
  admin = user.roles.includes('ROLE_ADMIN');
  byId('role').textContent = admin ? 'Администратор' : 'Читатель';
  byId('add').hidden = !admin;
  byId('gate').hidden = true;
  byId('app').hidden = false;
  return switchTab(false);
}

byId('login').onsubmit = action(async () => {
  const form = byId('login').elements;
  const user = await request('auth/login', 'POST', {email: form.email.value, password: form.password.value});
  form.password.value = '';
  await enter(user);
});
byId('logout').onclick = action(async () => {
  await request('auth/logout', 'POST');
  signedOut();
});
byId('matchesTab').onclick = byId('refresh').onclick = action(() => switchTab(false));
byId('heroesTab').onclick = action(() => switchTab(true));
byId('match').onchange = action(scoreboard);
byId('add').onclick = action(() => editHero());
byId('close').onclick = () => modal.close();
byId('search').onsubmit = action(() => {
  search = byId('term').value.trim();
  return showHeroes();
});
byId('search').onreset = action(() => {
  search = byId('term').value = '';
  return showHeroes();
});
editor.onsubmit = action(async () => {
  const fields = editor.elements;
  const heroId = Number(fields.heroId.value);
  const values = {...currentHero, heroId, name: fields.name.value.trim(), className: fields.className.value.trim()};
  const update = !!currentHero.heroId;
  await request(update ? 'heroes/' + heroId : 'heroes', update ? 'PUT' : 'POST', values);
  modal.close();
  search = byId('term').value = values.name.slice(0,100);
  await showHeroes();
  byId('status').textContent = update ? 'Изменения сохранены.' : 'Герой добавлен.';
});
byId('confirm').onclick = action(async () => {
  await request('heroes/' + currentHero.heroId, 'DELETE');
  modal.close();
  search = byId('term').value = '';
  await showHeroes();
  byId('status').textContent = 'Герой удалён.';
});
request('auth/me').then(enter).catch(error => {
  if (!byId('app').hidden) byId('status').textContent = error.message;
});
