'use strict';
const test = require('node:test');
const assert = require('node:assert');
const fs = require('fs');
const os = require('os');
const path = require('path');

process.env.DATA_DIR = fs.mkdtempSync(path.join(os.tmpdir(), 'herzstein-'));
// Ein falsches Discord nimmt das Feedback entgegen.
const http = require('http');
const discord = { got: [], status: 204 };
const fakeDiscord = http.createServer((req, res) => {
  let b = '';
  req.on('data', (c) => { b += c; });
  req.on('end', () => { if (discord.status < 300) discord.got.push(JSON.parse(b)); res.writeHead(discord.status); res.end(); });
});
process.env.FEEDBACK_WEBHOOK = 'http://127.0.0.1:25399/hook';
test.before(() => new Promise((r) => fakeDiscord.listen(25399, '127.0.0.1', r)));
test.after(() => { fakeDiscord.closeAllConnections(); fakeDiscord.close(); });
const srv = require('./index.js');

async function withServer(fn) {
  srv.reset();
  await new Promise((r) => srv.server.listen(0, '127.0.0.1', r));
  const base = `http://127.0.0.1:${srv.server.address().port}`;
  const raw = async (method, p, body, headers = {}) => {
    const res = await fetch(base + p, { method, headers: { 'Content-Type': 'application/json', ...headers }, body });
    return [res.status, await res.json()];
  };
  const call = (method, p, body, headers) => raw(method, p, body ? JSON.stringify(body) : undefined, headers);
  call.raw = raw;
  try { await fn(call); } finally { await new Promise((r) => srv.server.close(r)); }
}

async function room(call, extra = {}) {
  const [s, host] = await call('POST', '/rooms', { name: 'Tay', seats: [{}, {}, { ai: true }, {}], ...extra });
  assert.equal(s, 200);
  return host;
}

test('Raum erstellen, beitreten, starten, Züge in Reihenfolge', () => withServer(async (call) => {
  const host = await room(call, { rules: 'powers=1,pacts=1,ring=0,ai=2' });
  const code = host.room.code;
  assert.match(code, /^[A-Z2-9]{5}$/);
  assert.equal(host.room.seats[2].ai, true);
  assert.equal(host.room.rules, 'powers=1,pacts=1,ring=0,ai=2');
  assert.match(host.topic, /^herzstein-[0-9a-f]{32}$/);

  const [s2, guest] = await call('POST', `/rooms/${code.toLowerCase()}/join`, { name: 'Mia' });
  assert.equal(s2, 200);
  assert.equal(guest.seat, 1);
  assert.notEqual(guest.topic, host.topic);

  assert.equal((await call('POST', `/rooms/${code}/start`, { token: guest.token }))[0], 403);
  assert.equal((await call('POST', `/rooms/${code}/move`, { token: host.token, seat: 0, index: 0, move: 'muster' }))[0], 409);

  const [, started] = await call('POST', `/rooms/${code}/start`, { token: host.token });
  assert.equal(started.room.started, true);
  assert.equal(started.room.seats[3].ai, true, 'freier Sitz wird KI');
  assert.equal((await call('POST', `/rooms/${code}/join`, { name: 'Zu spät' }))[0], 409);

  assert.equal((await call('POST', `/rooms/${code}/move`, { token: host.token, seat: 0, index: 0, move: 'pick:A,B,C' }))[0], 200);
  assert.equal((await call('POST', `/rooms/${code}/move`, { token: guest.token, seat: 1, index: 0, move: 'muster' }))[0], 409);
  assert.equal((await call('POST', `/rooms/${code}/move`, { token: guest.token, seat: 0, index: 1, move: 'muster' }))[0], 403);
  assert.equal((await call('POST', `/rooms/${code}/move`, { token: guest.token, seat: 1, index: 1, move: 'rm -rf' }))[0], 400);
  assert.equal((await call('POST', `/rooms/${code}/move`, { token: guest.token, seat: 1, index: 1, move: 'pact:2' }))[0], 200);
  // Jeder Mitspieler darf für die KI ziehen – auch der Gast.
  assert.equal((await call('POST', `/rooms/${code}/move`, { token: guest.token, seat: 2, index: 2, move: 'muster' }))[0], 200);
  assert.equal((await call('POST', `/rooms/${code}/move`, { token: 'fremd', seat: 3, index: 3, move: 'muster' }))[0], 403);

  const [, v] = await call('GET', `/rooms/${code}?since=1`);
  assert.equal(v.total, 3);
  assert.deepEqual(v.moves, [{ seat: 1, move: 'pact:2' }, { seat: 2, move: 'muster', ai: true }], 'KI-Züge sind gekennzeichnet');
  const raw = JSON.stringify(v);
  assert.ok(!raw.includes(host.token) && !raw.includes(host.topic), 'keine Tokens und Themen nach außen');

  // Zurück in den Raum mit dem Token.
  const [sm, mine] = await call('POST', `/rooms/${code}/me`, { token: guest.token });
  assert.equal(sm, 200);
  assert.equal(mine.seat, 1);
  assert.equal(mine.topic, guest.topic);

  const [, after] = await call('POST', `/rooms/${code}/ai`, { token: host.token, seat: 1 });
  assert.equal(after.room.seats[1].ai, true);
}));

test('Zugzeit: nach Ablauf darf jeder Mitspieler für den säumigen Sitz ziehen', () => withServer(async (call) => {
  const host = await room(call, { turnSeconds: 60 });
  const code = host.room.code;
  const [, guest] = await call('POST', `/rooms/${code}/join`, { name: 'Mia' });
  await call('POST', `/rooms/${code}/start`, { token: host.token });
  assert.equal((await call('GET', `/rooms/${code}`))[1].timeLeft, 60);
  assert.equal((await call('POST', `/rooms/${code}/move`, { token: guest.token, seat: 0, index: 0, move: 'muster' }))[0], 403, 'noch Zeit');
  srv.rooms.get(code).lastMoveAt -= 61 * 1000;
  assert.equal((await call('GET', `/rooms/${code}`))[1].timeLeft, 0);
  assert.equal((await call('POST', `/rooms/${code}/move`, { token: guest.token, seat: 0, index: 0, move: 'muster' }))[0], 200);
  const [, v] = await call('GET', `/rooms/${code}`);
  assert.equal(v.moves[0].timeout, true);
  assert.ok(v.timeLeft >= 59, 'Uhr läuft neu');
  // Ungültige Zugzeit fällt auf „ohne Limit“ zurück.
  const other = await room(call, { turnSeconds: 7 });
  assert.equal(other.room.turnSeconds, 0);
}));

test('Chat, öffentliche Liste, Zuschauen', () => withServer(async (call) => {
  const pub = await room(call, { public: true, title: 'Offene Schlacht' });
  await room(call, { public: false });
  const [, list] = await call('GET', '/rooms');
  assert.equal(list.rooms.length, 1);
  assert.equal(list.rooms[0].title, 'Offene Schlacht');
  assert.equal(list.rooms[0].free, 2);

  const code = pub.room.code;
  assert.equal((await call('POST', `/rooms/${code}/chat`, { token: pub.token, text: '  Gnade!  ' }))[0], 200);
  assert.equal((await call('POST', `/rooms/${code}/chat`, { token: 'zuschauer', text: 'hi' }))[0], 403);
  assert.equal((await call('POST', `/rooms/${code}/chat`, { token: pub.token, text: '' }))[0], 400);
  await call('POST', `/rooms/${code}/chat`, { token: pub.token, text: 'x'.repeat(500) });
  // Zuschauer lesen ohne Token mit.
  const [, v] = await call('GET', `/rooms/${code}?chat=0`);
  assert.equal(v.chat[0].text, 'Gnade!');
  assert.equal(v.chat[0].name, 'Tay');
  assert.equal(v.chat[1].text.length, 140);
  assert.equal((await call('GET', `/rooms/${code}?chat=1`))[1].chat.length, 1);
}));

test('Ergebnis und Rangliste', () => withServer(async (call) => {
  const host = await room(call);
  const code = host.room.code;
  const [, guest] = await call('POST', `/rooms/${code}/join`, { name: 'Mia' });
  await call('POST', `/rooms/${code}/start`, { token: host.token });
  assert.equal((await call('POST', `/rooms/${code}/result`, { token: host.token, order: [1, 0, 2, 3] }))[0], 409, 'zu kurz');
  for (let i = 0; i < 8; i++) await call('POST', `/rooms/${code}/move`, { token: host.token, seat: 0, index: i, move: 'muster' });
  assert.equal((await call('POST', `/rooms/${code}/result`, { token: host.token, order: [1, 1, 2, 3] }))[0], 400);
  // Eine Meldung allein wertet noch nichts – die Antwort hat aber dieselbe Form wie immer.
  const [s1, first] = await call('POST', `/rooms/${code}/result`, { token: guest.token, order: [1, 0, 2, 3] });
  assert.equal(s1, 200);
  assert.deepEqual(first.leaderboard, []);
  assert.equal((await call('POST', `/rooms/${code}/result`, { token: guest.token, order: [1, 0, 2, 3] }))[1].leaderboard.length, 0, 'dieselbe Stimme zählt nicht doppelt');
  const [s, r] = await call('POST', `/rooms/${code}/result`, { token: host.token, order: [1, 0, 2, 3] });
  assert.equal(s, 200);
  assert.equal(r.leaderboard[0].name, 'Mia');
  assert.ok(r.leaderboard[0].rating > 1000);
  assert.equal(r.leaderboard[1].name, 'Tay');
  assert.ok(r.leaderboard[1].rating < r.leaderboard[0].rating, 'Platz 2 unter Platz 1');
  assert.ok(!r.leaderboard.some((e) => e.name === 'KI'), 'die KI steht nicht in der Rangliste');
  assert.deepEqual(Object.keys(r.leaderboard[0]).sort(), ['games', 'name', 'rating', 'wins']);
  // Eine weitere Meldung zählt nicht doppelt.
  const before = r.leaderboard[0].rating;
  const [, again] = await call('POST', `/rooms/${code}/result`, { token: host.token, order: [0, 1, 2, 3] });
  assert.equal(again.already, true);
  assert.equal((await call('GET', '/leaderboard'))[1].leaderboard[0].rating, before);
  assert.equal((await call('POST', `/rooms/${code}/move`, { token: host.token, seat: 0, index: 8, move: 'muster' }))[0], 409, 'beendet');
}));

test('Räume und Rangliste überstehen einen Neustart', () => withServer(async (call) => {
  const host = await room(call);
  await call('POST', `/rooms/${host.room.code}/chat`, { token: host.token, text: 'bleib' });
  srv.flush();
  srv.reset();
  assert.equal(srv.rooms.size, 0);
  srv.load();
  const [s, v] = await call('GET', `/rooms/${host.room.code}?chat=0`);
  assert.equal(s, 200);
  assert.equal(v.chat[0].text, 'bleib');
  assert.equal((await call('POST', `/rooms/${host.room.code}/me`, { token: host.token }))[1].seat, 0);
}));

test('Ungültige Räume', () => withServer(async (call) => {
  assert.equal((await call('POST', '/rooms', { seats: [{}] }))[0], 400);
  assert.equal((await call('POST', '/rooms', { seats: new Array(13).fill({}) }))[0], 400);
  assert.equal((await call('POST', '/rooms', { seats: [{}, {}], rules: 'x;rm' }))[0], 400);
  assert.equal((await call('GET', '/rooms/ZZZZZ'))[0], 404);
  assert.equal((await call('GET', '/health'))[1].ok, true);
}));

test('Koop: Gastgeber lädt Stand hoch, Mitwächter schicken Befehle', () => withServer(async (call) => {
  const [s, host] = await call('POST', '/coop', { name: 'Tay' });
  assert.equal(s, 200);
  assert.match(host.code, /^[A-Z2-9]{5}$/);
  const [s2, g] = await call('POST', `/coop/${host.code.toLowerCase()}/join`, { name: 'Mia' });
  assert.equal(s2, 200);
  assert.equal(g.host, 'Tay');

  // Noch kein Stand
  let [, v] = await call('GET', `/coop/${host.code}`);
  assert.equal(v.state, null);
  assert.deepEqual(v.guests, ['Mia']);

  const big = JSON.stringify({ tiles: 'x'.repeat(100000) });
  let [s3, st] = await call('POST', `/coop/${host.code}/state`, { token: host.token, state: big, after: 0 });
  assert.equal(s3, 200);
  assert.equal(st.version, 1);
  [, v] = await call('GET', `/coop/${host.code}?since=0`);
  assert.equal(v.state, big);
  [, v] = await call('GET', `/coop/${host.code}?since=1`);
  assert.equal(v.state, null, 'unveränderter Stand wird nicht erneut geschickt');

  // Befehle: nur Mitwächter, nur gültige Form
  assert.equal((await call('POST', `/coop/${host.code}/cmd`, { token: host.token, cmd: 'dig:3,4,1' }))[0], 403);
  assert.equal((await call('POST', `/coop/${host.code}/cmd`, { token: g.token, cmd: 'rm -rf /' }))[0], 400);
  assert.equal((await call('POST', `/coop/${host.code}/cmd`, { token: g.token, cmd: 'dig:3,4,1' }))[0], 200);
  assert.equal((await call('POST', `/coop/${host.code}/cmd`, { token: g.token, cmd: 'hand:12.5,3.5,10.5,4.5' }))[0], 200);
  [, st] = await call('POST', `/coop/${host.code}/state`, { token: host.token, after: 0 });
  assert.deepEqual(st.cmds.map((c) => c.cmd), ['dig:3,4,1', 'hand:12.5,3.5,10.5,4.5']);
  assert.equal(st.cmds[0].by, 'Mia');
  [, st] = await call('POST', `/coop/${host.code}/state`, { token: host.token, after: st.cmds[1].id });
  assert.equal(st.cmds.length, 0, 'bestätigte Befehle verschwinden');
  assert.equal((await call('POST', `/coop/${host.code}/state`, { token: g.token, state: '{}' }))[0], 403);

  // Höchstens drei Mitwächter; Schließen beendet
  for (let i = 0; i < 2; i++) assert.equal((await call('POST', `/coop/${host.code}/join`, {}))[0], 200);
  assert.equal((await call('POST', `/coop/${host.code}/join`, {}))[0], 409);
  await call('POST', `/coop/${host.code}/close`, { token: host.token });
  [, v] = await call('GET', `/coop/${host.code}`);
  assert.equal(v.closed, true);
  assert.equal((await call('POST', `/coop/${host.code}/cmd`, { token: g.token, cmd: 'dig:1,1,1' }))[0], 409);
}));

test('PvP: Lobby, Start, Gebiete austauschen', () => withServer(async (call) => {
  const [s, host] = await call('POST', '/pvp', { name: 'Tay' });
  assert.equal(s, 200);
  assert.equal(host.seat, 0);
  assert.equal((await call('POST', `/pvp/${host.code}/start`, { token: host.token }))[0], 409, 'allein geht nicht');
  const [, mia] = await call('POST', `/pvp/${host.code.toLowerCase()}/join`, { name: 'Mia' });
  assert.equal(mia.seat, 1);
  assert.equal((await call('GET', `/pvp/${host.code}?token=${mia.token}`))[1].you, 1);
  assert.equal((await call('POST', `/pvp/${host.code}/state`, { token: mia.token, state: 'x' }))[0], 409, 'erst nach dem Start');
  assert.equal((await call('POST', `/pvp/${host.code}/start`, { token: mia.token }))[0], 403);
  const [s2, started] = await call('POST', `/pvp/${host.code}/start`, { token: host.token });
  assert.equal(s2, 200);
  assert.equal(started.started, true);
  assert.ok(started.seed > 0);
  assert.equal((await call('POST', `/pvp/${host.code}/join`, {}))[0], 409, 'nach dem Start kein Beitritt');

  let [, v] = await call('POST', `/pvp/${host.code}/state`, { token: host.token, state: 'AAA', info: { day: 2, wave: 1, heart: 90 } });
  assert.deepEqual(v.states, [{ seat: 0, state: 'AAA' }]);
  [, v] = await call('POST', `/pvp/${host.code}/state`, { token: mia.token, state: 'BBB', since: v.version });
  assert.deepEqual(v.states, [{ seat: 1, state: 'BBB' }], 'nur Neues');
  assert.equal(v.players[0].info.day, 2);
  assert.equal((await call('POST', `/pvp/${host.code}/state`, { token: mia.token, state: 'x'.repeat(40000) }))[0], 413);
  // Taten gegen Mitspieler und Söldnerhelden reisen in der Info mit, bereinigt
  [, v] = await call('POST', `/pvp/${host.code}/state`, { token: host.token, info: {
    day: 3, pop: 40, guild: 9, rep: 300, mercs: ['Ardo', '', 'x'.repeat(99)],
    acts: [{ id: 1, to: 1, kind: 'poach', name: 'Selka' }, { id: 2, to: 1, kind: 'nuke' }, { id: 3, to: 1, kind: 'raid', building: true, kills: 99 },
      { id: 4, to: 1, kind: 'invade', name: 'ROTZAHN:120:14;'.repeat(9) }, { id: 5, to: 1, kind: 'invres', kills: 9 }],
    fallenTo: 1, conquered: 99,
  } });
  const hi = v.players[0].info;
  assert.equal(hi.guild, 3); assert.equal(hi.rep, 100); assert.equal(hi.pop, 40);
  assert.deepEqual(hi.mercs, ['Ardo', 'x'.repeat(40)]);
  assert.equal(hi.acts.length, 4, 'unbekannte Taten fallen weg');
  assert.equal(hi.acts[2].name, 'ROTZAHN:120:14;'.repeat(9), 'das ganze Heer kommt an');
  assert.equal(hi.acts[3].kills, 9);
  assert.equal(hi.fallenTo, 1);
  assert.equal(hi.conquered, -1);
  assert.equal(hi.acts[1].kills, 5);
  assert.deepEqual(hi.ally, [], 'ohne Bündnis leer');
  [, v] = await call('POST', `/pvp/${host.code}/state`, { token: mia.token, info: { ally: [0, 0, 9, 'x'], acts: [{ id: 1, to: 0, kind: 'tribute', name: 'GOLD', kills: 9999 }] } });
  assert.deepEqual(v.players[1].info.ally, [0], 'Bündnisse: nur gültige Sitze, je einmal');
  assert.equal(v.players[1].info.acts[0].kills, 500, 'Tribut ist gedeckelt');
  assert.equal(hi.npc, null, 'ohne Kult kein Kult-Datensatz');
  // Der gemeinsame Kult: Zustand nur aus der Liste, Namen gekürzt, Herkunft im Sitzbereich
  [, v] = await call('POST', `/pvp/${host.code}/state`, { token: host.token, info: {
    npc: { d: 250.7, v: 3, st: 'PUPPET', o: 1, r: 'R'.repeat(80), y: 'HANDEL<script>', f: 'PLAYER' },
  } });
  const npc = v.players[0].info.npc;
  assert.deepEqual(npc, { d: 250, v: 3, st: 'PUPPET', o: 1, r: 'R'.repeat(40), y: 'HANDEL', f: 'PLAYER' });
  [, v] = await call('POST', `/pvp/${host.code}/state`, { token: host.token, info: { npc: { d: 5, v: 4, st: 'BOOM' } } });
  assert.deepEqual(v.players[0].info.npc, { d: 5 }, 'unbekannter Zustand fällt weg');
  [, v] = await call('POST', `/pvp/${host.code}/state`, { token: host.token, info: {
    npcs: [{ k: 1, d: 9, v: 2, st: 'RUINS', o: 0 }, { k: 2, d: 3 }, { k: 0, d: 1 }, { k: 99, d: 1 }, null],
  } });
  assert.deepEqual(v.players[0].info.npcs, [{ k: 1, d: 9, v: 2, st: 'RUINS', o: 0 }, { k: 2, d: 3 }], 'je Neutrum ein Kult');

  await call('POST', `/pvp/${host.code}/close`, { token: mia.token });
  [, v] = await call('GET', `/pvp/${host.code}`);
  assert.equal(v.players[1].left, true);
  await call('POST', `/pvp/${host.code}/close`, { token: host.token });
  [, v] = await call('GET', `/pvp/${host.code}`);
  assert.equal(v.closed, true);
}));

async function until(fn) {
  for (let i = 0; i < 100 && !fn(); i++) await new Promise((r) => setTimeout(r, 20));
  assert.ok(fn(), 'Zeit abgelaufen');
}

test('Feedback: geht an Discord, ohne Erwähnungen, doppelt nur einmal', () => withServer(async (call) => {
  discord.got = []; discord.status = 204;
  const entry = { id: 'a1', kind: 'idea', text: 'Rätsel!\n@everyone', name: 'David', info: 'v0.3 · Tag 4' };
  assert.equal((await call('POST', '/feedback', entry))[0], 200);
  assert.equal((await call('POST', '/feedback', entry))[0], 200);
  await until(() => discord.got.length === 1 && srv.feedbackPending.length === 0);
  const m = discord.got[0];
  assert.deepEqual(m.allowed_mentions, { parse: [] });
  assert.equal(m.embeds[0].description, 'Rätsel!\n@everyone');
  assert.equal(m.embeds[0].author.name, 'David');
  assert.equal(m.embeds[0].footer.text, 'v0.3 · Tag 4');
  const [, health] = await call('GET', '/health');
  assert.equal(health.feedback, true);
  assert.ok(!JSON.stringify(health).includes('25399'), 'Webhook bleibt geheim');
}));

test('Feedback: Unsinn abgelehnt, zu viel gebremst', () => withServer(async (call) => {
  discord.got = []; discord.status = 204;
  assert.equal((await call('POST', '/feedback', { kind: 'idea', text: '  ' }))[0], 400);
  assert.equal((await call('POST', '/feedback', { kind: 'constructor', text: 'Hallo' }))[0], 400);
  assert.equal((await call('GET', '/feedback'))[0], 405);
  for (let i = 0; i < 10; i++) assert.equal((await call('POST', '/feedback', { kind: 'bug', text: `Fehler ${i}` }))[0], 200);
  assert.equal((await call('POST', '/feedback', { kind: 'bug', text: 'noch einer' }))[0], 429);
  await until(() => discord.got.length === 10);
}));

test('Feedback: bleibt gespeichert, wenn Discord ausfällt', () => withServer(async (call) => {
  discord.got = []; discord.status = 500;
  assert.equal((await call('POST', '/feedback', { id: 'b1', kind: 'praise', text: 'Schön hier unten' }))[0], 200);
  await new Promise((r) => setTimeout(r, 100));
  srv.reset();
  srv.feedbackLoad();
  assert.equal(srv.feedbackPending[0].text, 'Schön hier unten');
  assert.equal(discord.got.length, 0);
}));
test('PvP: KI-Sitze, allein mit KI starten, Länge', () => withServer(async (call) => {
  const [, host] = await call('POST', '/pvp', { name: 'Tay', length: 'epic' });
  let [, v] = await call('GET', `/pvp/${host.code}`);
  assert.equal(v.length, 'epic');
  assert.equal(v.ai, 0); assert.equal(v.seats, 1); assert.deepEqual(v.aiSeats, []);
  assert.equal((await call('GET', `/pvp/${(await call('POST', '/pvp', { name: 'X', length: 'ewig' }))[1].code}`))[1].length, 'normal');

  const [, mia] = await call('POST', `/pvp/${host.code}/join`, { name: 'Mia' });
  assert.equal((await call('POST', `/pvp/${host.code}/ai`, { token: mia.token, ai: 1 }))[0], 403, 'nur der Gastgeber');
  assert.equal((await call('POST', `/pvp/${host.code}/ai`, { token: host.token, ai: 4 }))[0], 400);
  assert.equal((await call('POST', `/pvp/${host.code}/ai`, { token: host.token, ai: 3 }))[0], 409, 'mehr als 4 Sitze');
  const [s, withAi] = await call('POST', `/pvp/${host.code}/ai`, { token: host.token, ai: 2 });
  assert.equal(s, 200);
  assert.equal(withAi.ai, 2); assert.equal(withAi.seats, 4); assert.deepEqual(withAi.aiSeats, [2, 3]);
  assert.equal((await call('POST', `/pvp/${host.code}/join`, { name: 'Zu viel' }))[0], 409, 'KI belegt die Plätze');
  // Mia geht – die KI-Sitze rücken nach.
  await call('POST', `/pvp/${host.code}/close`, { token: mia.token });
  [, v] = await call('GET', `/pvp/${host.code}`);
  assert.deepEqual(v.aiSeats, [1, 2]); assert.equal(v.seats, 3);
  await call('POST', `/pvp/${host.code}/ai`, { token: host.token, ai: 1 });
  const [s2, st] = await call('POST', `/pvp/${host.code}/start`, { token: host.token });
  assert.equal(s2, 200, 'allein mit KI erlaubt');
  assert.equal(st.started, true); assert.ok(st.seed > 0); assert.deepEqual(st.aiSeats, [1]);
  assert.equal((await call('POST', `/pvp/${host.code}/ai`, { token: host.token, ai: 2 }))[0], 409, 'nach dem Start fest');
}));

test('PvP: Ergebnis geht in die Rangliste', () => withServer(async (call) => {
  const [, host] = await call('POST', '/pvp', { name: 'Tay' });
  const [, mia] = await call('POST', `/pvp/${host.code}/join`, { name: 'Mia' });
  await call('POST', `/pvp/${host.code}/ai`, { token: host.token, ai: 1 });
  assert.equal((await call('POST', `/pvp/${host.code}/result`, { token: host.token, order: [1, 0, 2] }))[0], 409, 'erst nach dem Start');
  await call('POST', `/pvp/${host.code}/start`, { token: host.token });
  assert.equal((await call('POST', `/pvp/${host.code}/result`, { token: 'fremd', order: [1, 0, 2] }))[0], 403);
  assert.equal((await call('POST', `/pvp/${host.code}/result`, { token: host.token, order: [1, 0] }))[0], 400);
  assert.equal((await call('POST', `/pvp/${host.code}/result`, { token: host.token, order: [1, 1, 2] }))[0], 400);
  assert.equal((await call('POST', `/pvp/${host.code}/result`, { token: host.token, order: [1, 0, 3] }))[0], 400);
  assert.equal((await call('POST', `/pvp/${host.code}/result`, { token: host.token, order: 'x' }))[0], 400);
  const [s, r] = await call('POST', `/pvp/${host.code}/result`, { token: mia.token, order: [1, 2, 0] });
  assert.equal(s, 200);
  assert.equal(r.leaderboard[0].name, 'Mia');
  assert.ok(r.leaderboard[0].rating > 1000);
  assert.ok(r.leaderboard[1].rating < 1000, 'Tay hinter der KI');
  assert.equal(srv.board.get('KI').games, 1, 'KI-Sitz zählt als KI');
  const [, again] = await call('POST', `/pvp/${host.code}/result`, { token: host.token, order: [0, 1, 2] });
  assert.equal(again.already, true);
  assert.equal((await call('GET', '/leaderboard'))[1].leaderboard[0].name, 'Mia');
  assert.equal((await call('GET', `/pvp/${host.code}`))[1].finished, true);
}));

async function withClock(fn) {
  let t = 1_000_000;
  srv.setNow(() => t);
  try { await fn((ms) => { t += ms; }); } finally { srv.setNow(null); }
}

test('Spielersuche: nahe Wertungen kommen in einen gestarteten Raum', () => withServer((call) => withClock(async () => {
  srv.board.set('Tay', { rating: 1050, games: 3, wins: 2 });
  const [s, a] = await call('POST', '/match', { name: 'Tay' });
  assert.equal(s, 200);
  assert.match(a.ticket, /^[0-9a-f]{32}$/);
  let [, pa] = await call('GET', `/match/${a.ticket}`);
  assert.equal(pa.status, 'waiting');
  assert.equal(pa.window, 100); assert.equal(pa.queue, 1); assert.equal(pa.waited, 0);
  assert.equal((await call('GET', '/health'))[1].queue, 1);
  assert.equal((await call('GET', '/health'))[1].version, 6);

  const [, b] = await call('POST', '/match', { name: 'Mia', length: 'normal', size: 2 });
  [, pa] = await call('GET', `/match/${a.ticket}`);
  const [, pb] = await call('GET', `/match/${b.ticket}`);
  assert.equal(pa.status, 'matched'); assert.equal(pb.status, 'matched');
  assert.equal(pa.code, pb.code);
  assert.notEqual(pa.seat, pb.seat);
  assert.notEqual(pa.token, pb.token);
  assert.equal(pa.ai, 0);
  assert.deepEqual(pa.players, ['Tay', 'Mia']);
  const [, v] = await call('GET', `/pvp/${pa.code}?token=${pb.token}`);
  assert.equal(v.started, true); assert.ok(v.seed > 0);
  assert.equal(v.you, pb.seat); assert.equal(v.seats, 2); assert.equal(v.length, 'normal');
  assert.equal((await call('POST', `/pvp/${pa.code}/state`, { token: pa.token, state: 'AAA' }))[0], 200);
  assert.equal((await call('GET', '/health'))[1].queue, 0);
})));

test('Spielersuche: Fenster wächst, bis weit Entfernte zusammenpassen', () => withServer((call) => withClock(async (advance) => {
  srv.board.set('Hoch', { rating: 1300, games: 10, wins: 8 });
  const [, a] = await call('POST', '/match', { name: 'Hoch' });
  const [, b] = await call('POST', '/match', { name: 'Neu' }); // 1000
  assert.equal((await call('GET', `/match/${b.ticket}`))[1].status, 'waiting', '300 auseinander');
  advance(10_000); // Fenster 200
  let [, pa] = await call('GET', `/match/${a.ticket}`);
  assert.equal(pa.status, 'waiting'); assert.equal(pa.window, 200); assert.equal(pa.waited, 10); assert.equal(pa.queue, 2);
  await call('GET', `/match/${b.ticket}`);
  advance(10_000); // 20 s → Fenster 300
  [, pa] = await call('GET', `/match/${a.ticket}`);
  assert.equal(pa.status, 'matched');
  assert.equal(pa.ai, 0);
  assert.equal((await call('GET', `/match/${b.ticket}`))[1].code, pa.code);
})));

test('Spielersuche: nach der Wartezeit füllt die KI auf', () => withServer((call) => withClock(async (advance) => {
  srv.board.set('Weit', { rating: 2000, games: 50, wins: 40 });
  const [, a] = await call('POST', '/match', { name: 'Tay', size: 3 });
  const [, b] = await call('POST', '/match', { name: 'Mia', size: 4 });
  const [, far] = await call('POST', '/match', { name: 'Weit', size: 3 });
  assert.equal((await call('GET', `/match/${a.ticket}`))[1].status, 'waiting', 'nur zwei von drei');
  advance(srv.MATCH.aiAfterMs - 1000);
  assert.equal((await call('GET', `/match/${a.ticket}`))[1].status, 'waiting');
  await call('GET', `/match/${b.ticket}`);
  advance(1000);
  const [, pa] = await call('GET', `/match/${a.ticket}`);
  assert.equal(pa.status, 'matched');
  assert.deepEqual(pa.players, ['Tay', 'Mia']);
  assert.equal(pa.ai, 1, 'kleinste gewünschte Größe: 3');
  const [, v] = await call('GET', `/pvp/${pa.code}`);
  assert.equal(v.seats, 3); assert.deepEqual(v.aiSeats, [2]); assert.equal(v.started, true);
  // Der Weitentfernte bekommt nach seiner eigenen Wartezeit KI-Gegner.
  const [, pf] = await call('GET', `/match/${far.ticket}`);
  assert.equal(pf.status, 'matched');
  assert.deepEqual(pf.players, ['Weit']); assert.equal(pf.ai, 2); assert.equal(pf.seat, 0);
})));

test('Spielersuche: Abbrechen, Länge trennt, Verfall', () => withServer((call) => withClock(async (advance) => {
  assert.equal((await call('POST', '/match', { name: 'A', size: 5 }))[0], 400);
  assert.equal((await call('POST', '/match', { name: 'A', length: 'ewig' }))[0], 400);
  const [, a] = await call('POST', '/match', { name: 'A', length: 'short' });
  const [, b] = await call('POST', '/match', { name: 'B', length: 'long' });
  assert.equal((await call('GET', `/match/${a.ticket}`))[1].status, 'waiting', 'andere Länge');
  assert.equal((await call('GET', `/match/${a.ticket}`))[1].queue, 1);
  assert.equal((await call('POST', `/match/${b.ticket}/cancel`))[0], 200);
  assert.equal((await call('GET', `/match/${b.ticket}`))[0], 404);
  const [, c] = await call('POST', '/match', { name: 'C', length: 'short' });
  const [, pa] = await call('GET', `/match/${a.ticket}`);
  assert.equal(pa.status, 'matched');
  assert.equal((await call('GET', `/pvp/${pa.code}`))[1].length, 'short');
  const [sc, cc] = await call('POST', `/match/${c.ticket}/cancel`);
  assert.equal(sc, 409, 'schon vermittelt'); assert.equal(cc.code, pa.code);
  // Wer 60 s nicht nachfragt, fliegt aus der Schlange.
  const [, d] = await call('POST', '/match', { name: 'D', length: 'epic' });
  advance(61_000);
  assert.equal((await call('GET', `/match/${d.ticket}`))[0], 404);
  assert.equal((await call('GET', '/health'))[1].queue, 0);
})));

/** Raum mit [names.length] Menschen, gestartet und mit genug Zügen für ein Ergebnis. */
async function playedRoom(call, names, seats = names.map(() => ({}))) {
  const [, host] = await call('POST', '/rooms', { name: names[0], seats });
  const code = host.room.code;
  const tokens = [host.token];
  for (const name of names.slice(1)) tokens.push((await call('POST', `/rooms/${code}/join`, { name }))[1].token);
  await call('POST', `/rooms/${code}/start`, { token: host.token });
  for (let i = 0; i < seats.length * 2; i++) await call('POST', `/rooms/${code}/move`, { token: host.token, seat: 0, index: i, move: 'muster' });
  const report = async (i, order) => (await call('POST', `/rooms/${code}/result`, { token: tokens[i], order }))[1];
  return { code, tokens, report };
}

test('Kaputte Anfragen werden abgelehnt, der Server läuft weiter', () => withServer(async (call) => {
  const code = (await room(call)).room.code;
  const coop = (await call('POST', '/coop', { name: 'Tay' }))[1].code;
  const pvp = (await call('POST', '/pvp', { name: 'Tay' }))[1].code;
  const big = JSON.stringify({ name: 'x'.repeat(20000) });
  const paths = ['/rooms', '/coop', '/pvp', `/rooms/${code}/join`, `/coop/${coop}/join`, `/pvp/${pvp}/join`];
  for (const p of paths) for (const body of ['{', 'null', '[]', '[{}]', '"x"', '7', big]) {
    const [s, o] = await call.raw('POST', p, body);
    assert.equal(s, body === big ? 413 : 400, `${p} ${body.slice(0, 10)}`);
    assert.equal(typeof o.error, 'string');
    assert.equal((await call('GET', '/health'))[0], 200);
  }
  assert.equal((await call.raw('POST', `/coop/${coop}/state`, 'x'.repeat(900 * 1024)))[0], 413);
  for (const p of [`/rooms/${code}`, `/coop/${coop}`, `/pvp/${pvp}`]) for (const word of ['toString', 'constructor', '__proto__', 'hasOwnProperty']) {
    assert.equal((await call('POST', `${p}/${word}`, {}))[0], 404, `${p}/${word}`);
    assert.equal((await call('GET', '/health'))[0], 200);
  }
  assert.equal((await call('POST', `/pvp/${pvp}/join`, { name: 'Mia' }))[0], 200);
}));

test('Rangliste: nur übereinstimmende Meldungen mehrerer Menschen zählen', () => withServer(async (call) => {
  // Allein gegen die KI: beendet, aber nicht gewertet.
  const solo = await playedRoom(call, ['Tay'], [{}, { ai: true }]);
  assert.deepEqual((await solo.report(0, [0, 1])).leaderboard, []);
  assert.equal((await call('GET', `/rooms/${solo.code}`))[1].finished, true);
  // Zwei Menschen, zwei Meinungen: keine Wertung, auch nicht später.
  const split = await playedRoom(call, ['Tay', 'Mia']);
  await split.report(0, [0, 1]);
  assert.deepEqual((await split.report(1, [1, 0])).leaderboard, []);
  assert.equal((await split.report(1, [0, 1])).already, true);
  // Drei Menschen: zwei gleiche Meldungen genügen, ein Lügner ändert nichts.
  const three = await playedRoom(call, ['Tay', 'Mia', 'Ole']);
  await three.report(2, [2, 0, 1]);
  assert.equal((await three.report(0, [0, 1, 2])).leaderboard.length, 0);
  const { leaderboard } = await three.report(1, [0, 1, 2]);
  assert.deepEqual(leaderboard.map((e) => e.name), ['Tay', 'Mia', 'Ole']);
  // Vier Menschen: zwei gleiche sind keine Mehrheit.
  const four = await playedRoom(call, ['A', 'B', 'C', 'D']);
  await four.report(0, [0, 1, 2, 3]);
  assert.equal((await four.report(1, [0, 1, 2, 3])).pending, true);
  assert.equal((await four.report(2, [0, 1, 2, 3])).pending, undefined);
  assert.equal(srv.board.get('A').games, 1);
}));

test('Ein Sitz namens __proto__ ist nur ein Name', () => withServer(async (call) => {
  for (const name of ['__proto__', 'constructor']) {
    const r = await playedRoom(call, [name, 'Mia']);
    await r.report(0, [0, 1]);
    const { leaderboard } = await r.report(1, [0, 1]);
    assert.ok(leaderboard.find((e) => e.name === name).rating > 1000);
    assert.ok(leaderboard.every((e) => Number.isFinite(e.rating)));
  }
  assert.equal({}.rating, undefined);
  assert.equal(Object.games, undefined);
  const before = (await call('GET', '/leaderboard'))[1];
  srv.flush(); srv.reset(); srv.load();
  assert.deepEqual((await call('GET', '/leaderboard'))[1], before, 'übersteht Speichern und Laden');
}));

test('Alte und beschädigte Ranglisten werden gelesen, die Größe ist begrenzt', () => withServer(async (call) => {
  const file = path.join(process.env.DATA_DIR, 'leaderboard.json');
  const old = { Tay: { rating: 1100, games: 3, wins: 2 }, Kaputt: { rating: null, games: null, wins: 1 }, Leer: null };
  for (let i = 0; i < 6000; i++) old[`n${i}`] = { rating: 1000, games: 1, wins: 0 };
  fs.writeFileSync(file, JSON.stringify(old));
  srv.load();
  assert.deepEqual((await call('GET', '/leaderboard'))[1].leaderboard[0], { name: 'Tay', rating: 1100, games: 3, wins: 2 });
  assert.equal(srv.board.get('Kaputt').rating, 1000);
  const r = await playedRoom(call, ['Tay', 'Mia']);
  await r.report(0, [1, 0]); await r.report(1, [1, 0]);
  assert.equal(srv.board.size, 5000);
  assert.equal(srv.board.get('Tay').games, 4, 'wer gerade gespielt hat, bleibt');
  fs.unlinkSync(file);
}));

test('Anfragebremse: Eröffnen, Codes raten, Fluten – laufende Partien bleiben erreichbar', () => withServer(async (call) => {
  const code = (await room(call)).room.code;
  const other = (await call('POST', '/coop', { name: 'Tay' }))[1].code;
  // Eröffnen: ein Vorrat von 20, davon höchstens 12 offene Koop-Partien
  const made = [];
  for (let i = 0; i < 25; i++) made.push((await call('POST', '/coop', { name: 'x' }))[0]);
  assert.equal(made.filter((s) => s === 200).length, 11);
  assert.ok(made.slice(11).every((s) => s === 429));
  assert.equal(srv.coops.size, 12);
  // Codes raten
  const tries = [];
  for (let i = 0; i < 40; i++) tries.push((await call('GET', `/rooms/ZZZ${'ABCDEFGH'[i >> 3]}${'ABCDEFGH'[i & 7]}`))[0]);
  assert.equal(tries.filter((s) => s === 404).length, 30);
  assert.equal(tries.at(-1), 429);
  assert.equal((await call('GET', `/rooms/${code}`))[0], 200, 'der eigene Raum geht weiter');
  assert.equal((await call('GET', `/coop/${other}`))[0], 200);
  // Ein fremder Code verrät sich nicht: 429 wie bei einem falschen
  srv.rooms.set('FREMD', { ...srv.rooms.get(code), code: 'FREMD' });
  assert.equal((await call('GET', '/rooms/FREMD'))[0], 429);
  srv.rooms.delete('FREMD');
  // Fluten
  let flooded = 0;
  for (let i = 0; i < 1500; i++) if ((await call('GET', '/health'))[0] === 429) flooded++;
  assert.ok(flooded > 0);
}));

test('Anfragebremse: vier Mitspieler hinter einem Anschluss merken nichts davon', () => withServer(async (call) => {
  // Zehn Minuten Spiel zu viert: je Sekunde alle Abfragen der App plus reichlich Kartenbefehle, die Uhr läuft im Zeitraffer.
  const real = Date.now;
  let now = real();
  Date.now = () => now;
  try {
    const [, host] = await call('POST', '/coop', { name: 'Tay' });
    const [, g] = await call('POST', `/coop/${host.code}/join`, { name: 'Mia' });
    for (let sec = 0; sec < 600; sec++) {
      now += 1000;
      const jobs = [call('POST', `/coop/${host.code}/state`, { token: host.token, state: 'x', after: 1e9 })];
      for (let k = 0; k < 3; k++) jobs.push(call('GET', `/coop/${host.code}?since=0`));
      for (let k = 0; k < 6; k++) jobs.push(call('POST', `/coop/${host.code}/cmd`, { token: g.token, cmd: 'dig:1,1,1' }));
      for (const [s] of await Promise.all(jobs)) assert.equal(s, 200);
    }
  } finally { Date.now = real; }
}));

test('Adresse: X-Forwarded-For zählt nur mit TRUST_PROXY, IPv6 je /64, Speicher begrenzt', () => withServer(async (call) => {
  const from = (remoteAddress, xff) => srv.addressOf({ socket: { remoteAddress }, headers: xff ? { 'x-forwarded-for': xff } : {} });
  assert.equal(from('1.2.3.4', '9.9.9.9'), '1.2.3.4');
  assert.equal(from('::ffff:1.2.3.4'), '1.2.3.4');
  assert.equal(from('2001:db8:1:2:3:4:5:6'), from('2001:0DB8:1:2::9'));
  assert.notEqual(from('2001:db8:1:2::1'), from('2001:db8:1:3::1'));
  const { execFileSync } = require('child_process');
  const script = "const s=require('./index.js');console.log(s.addressOf({socket:{remoteAddress:'10.0.0.1'},headers:{'x-forwarded-for':'6.6.6.6, 5.5.5.5'}}))";
  const out = execFileSync(process.execPath, ['-e', script], { cwd: __dirname, env: { ...process.env, TRUST_PROXY: '1' } });
  assert.equal(String(out).trim(), '5.5.5.5', 'die letzte Adresse stammt vom eigenen Proxy');
  for (let i = 0; i < 10001; i++) srv.clients.set(`x${i}`, {});
  await call('GET', '/health');
  assert.ok(srv.clients.size <= 10002);
}));

test('Nie gestartete Räume verschwinden nach 30 Minuten, laufende Fernpartien nicht', () => withServer(async (call) => {
  const old = 40 * 60 * 1000;
  const idle = await room(call, { turnSeconds: 86400 });
  const open = await room(call, { turnSeconds: 86400 });
  const running = await room(call, { turnSeconds: 86400 });
  await call('POST', `/rooms/${running.room.code}/start`, { token: running.token });
  for (const h of [idle, open, running]) srv.rooms.get(h.room.code).touched -= old;
  await call('GET', `/rooms/${open.room.code}`); // jemand wartet noch in der Lobby
  await call('GET', '/rooms');
  assert.deepEqual([...srv.rooms.keys()].sort(), [open.room.code, running.room.code].sort());
  srv.rooms.get(running.room.code).touched -= 10 * 24 * 60 * 60 * 1000;
  srv.sweep();
  assert.ok(srv.rooms.has(running.room.code), 'zwei Wochen Frist');
}));

test('Zugflut: ein Gerät kann die Zugliste nicht füllen', () => withServer(async (call) => {
  const [, host] = await call('POST', '/rooms', { name: 'Tay', seats: [{}, { ai: true }] });
  await call('POST', `/rooms/${host.room.code}/start`, { token: host.token });
  let ok = 0;
  for (let i = 0; i < 600; i++) if ((await call('POST', `/rooms/${host.room.code}/move`, { token: host.token, seat: 1, index: ok, move: 'muster' }))[0] === 200) ok++;
  assert.ok(ok >= 200 && ok < 300, `${ok} angenommen`);
  // Auch mit Geduld: höchstens 400 am Stück für fremde Sitze, danach muss jemand anderes oder der eigene Sitz ziehen.
  const real = Date.now;
  let now = real();
  Date.now = () => now;
  try {
    for (let i = 0; i < 400; i++) { now += 1000; if ((await call('POST', `/rooms/${host.room.code}/move`, { token: host.token, seat: 1, index: ok, move: 'muster' }))[0] === 200) ok++; }
    assert.equal(ok, 400);
    assert.equal((await call('POST', `/rooms/${host.room.code}/move`, { token: host.token, seat: 0, index: ok, move: 'muster' }))[0], 200);
    assert.equal((await call('POST', `/rooms/${host.room.code}/move`, { token: host.token, seat: 1, index: ok + 1, move: 'muster' }))[0], 200);
  } finally { Date.now = real; }
}));

test('PvP: Taten nur mit steigender Nummer und in Maßen; Token auch im Kopf', () => withServer(async (call) => {
  const [, host] = await call('POST', '/pvp', { name: 'Tay' });
  const [, mia] = await call('POST', `/pvp/${host.code}/join`, { name: 'Mia' });
  assert.equal((await call('GET', `/pvp/${host.code}`, undefined, { 'X-Token': mia.token }))[1].you, 1);
  assert.equal((await call('GET', `/pvp/${host.code}`, undefined, { 'X-Token': 'falsch' }))[1].you, undefined);
  await call('POST', `/pvp/${host.code}/start`, { token: host.token });
  const act = (id, name = '') => ({ id, to: 1, kind: 'raid', kills: 5, name });
  const sync = async (acts) => {
    const [s, v] = await call('POST', `/pvp/${host.code}/state`, { token: host.token, info: { day: 1, acts } });
    assert.equal(s, 200);
    return v.players[0].info.acts.map((a) => a.id);
  };
  const flood = Array.from({ length: 20 }, (_, i) => act(i + 1));
  assert.deepEqual(await sync(flood), [1, 2, 3, 4], 'der Rest wird still zurückgestellt');
  assert.deepEqual(await sync(flood), [1, 2, 3, 4]);
  srv.pvps.get(host.code).players[0].actPace.at -= 10 * 1000;
  assert.deepEqual(await sync(flood), [1, 2, 3, 4, 5], 'später geht die nächste durch');
  srv.pvps.get(host.code).players[0].actPace.at -= 60 * 1000;
  assert.deepEqual(await sync([act(3, 'anders'), act(9)]), [3, 9]);
  assert.deepEqual(await sync([act(8), act(9)]), [9], 'kleinere Nummern kommen nicht nach');
}));

test('Koop: Budget für Stände bremst nur übergroße', () => withServer(async (call) => {
  const [, host] = await call('POST', '/coop', { name: 'Tay' });
  for (let i = 0; i < 90; i++) srv.coops.set(`F${i}`, { state: 'x'.repeat(750 * 1024), touched: Date.now(), guests: [], version: 1, host: {} });
  const up = async (n) => (await call('POST', `/coop/${host.code}/state`, { token: host.token, state: 'x'.repeat(n) }))[0];
  assert.equal(await up(20000), 200, 'ein echter Stand passt immer');
  assert.equal(await up(700 * 1024), 503);
}));

test('Spielersuche: Grenzen je Adresse, volle Server lassen warten', () => withServer((call) => withClock(async (advance) => {
  let denied = null;
  for (let i = 0; i < 25 && !denied; i++) {
    const [st, o] = await call('POST', '/match', { name: `Bot${i}`, size: 2, length: ['short', 'normal', 'long', 'epic'][i % 4] });
    if (st !== 200) denied = [st, o.error];
  }
  assert.equal(denied[0], 429, 'eine Adresse kann den Server nicht mit Suchen füllen');
  srv.reset();
  const [, q] = await call('POST', '/match', { name: 'Tay', size: 2 });
  for (let i = 0; i < 200; i++) srv.pvps.set(`X${i}`, { players: [], touched: Date.now() });
  advance(31000);
  assert.equal((await call('GET', `/match/${q.ticket}`))[1].status, 'waiting');
  srv.pvps.clear();
  const [, hit] = await call('GET', `/match/${q.ticket}`);
  assert.equal(hit.status, 'matched');
  assert.ok(!('addr' in hit), 'Adressen bleiben auf dem Server');
})));
