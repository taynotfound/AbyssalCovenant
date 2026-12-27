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
  const call = async (method, p, body) => {
    const res = await fetch(base + p, { method, headers: { 'Content-Type': 'application/json' }, body: body ? JSON.stringify(body) : undefined });
    return [res.status, await res.json()];
  };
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
  assert.deepEqual(v.moves, [{ seat: 1, move: 'pact:2' }, { seat: 2, move: 'muster' }]);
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
  const [s, r] = await call('POST', `/rooms/${code}/result`, { token: guest.token, order: [1, 0, 2, 3] });
  assert.equal(s, 200);
  assert.equal(r.leaderboard[0].name, 'Mia');
  assert.ok(r.leaderboard[0].rating > 1000);
  assert.equal(r.leaderboard[1].name, 'Tay');
  assert.ok(r.leaderboard[1].rating < r.leaderboard[0].rating, 'Platz 2 unter Platz 1');
  assert.ok(!r.leaderboard.some((e) => e.name === 'KI'), 'die KI steht nicht in der Rangliste');
  // Zweite Meldung zählt nicht doppelt.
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
    acts: [{ id: 1, to: 1, kind: 'poach', name: 'Selka' }, { id: 2, to: 1, kind: 'nuke' }, { id: 3, to: 1, kind: 'raid', building: true, kills: 99 }],
  } });
  const hi = v.players[0].info;
  assert.equal(hi.guild, 3); assert.equal(hi.rep, 100); assert.equal(hi.pop, 40);
  assert.deepEqual(hi.mercs, ['Ardo', 'x'.repeat(40)]);
  assert.equal(hi.acts.length, 2, 'unbekannte Taten fallen weg');
  assert.equal(hi.acts[1].kills, 5);
  assert.equal(hi.npc, null, 'ohne Kult kein Kult-Datensatz');
  // Der gemeinsame Kult: Zustand nur aus der Liste, Namen gekürzt, Herkunft im Sitzbereich
  [, v] = await call('POST', `/pvp/${host.code}/state`, { token: host.token, info: {
    npc: { d: 250.7, v: 3, st: 'PUPPET', o: 1, r: 'R'.repeat(80), y: 'HANDEL<script>', f: 'PLAYER' },
  } });
  const npc = v.players[0].info.npc;
  assert.deepEqual(npc, { d: 250, v: 3, st: 'PUPPET', o: 1, r: 'R'.repeat(40), y: 'HANDEL', f: 'PLAYER' });
  [, v] = await call('POST', `/pvp/${host.code}/state`, { token: host.token, info: { npc: { d: 5, v: 4, st: 'BOOM' } } });
  assert.deepEqual(v.players[0].info.npc, { d: 5 }, 'unbekannter Zustand fällt weg');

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
  assert.equal(srv.board.KI.games, 1, 'KI-Sitz zählt als KI');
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
  srv.board.Tay = { rating: 1050, games: 3, wins: 2 };
  const [s, a] = await call('POST', '/match', { name: 'Tay' });
  assert.equal(s, 200);
  assert.match(a.ticket, /^[0-9a-f]{32}$/);
  let [, pa] = await call('GET', `/match/${a.ticket}`);
  assert.equal(pa.status, 'waiting');
  assert.equal(pa.window, 100); assert.equal(pa.queue, 1); assert.equal(pa.waited, 0);
  assert.equal((await call('GET', '/health'))[1].queue, 1);
  assert.equal((await call('GET', '/health'))[1].version, 5);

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
  srv.board.Hoch = { rating: 1300, games: 10, wins: 8 };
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
  srv.board.Weit = { rating: 2000, games: 50, wins: 40 };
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
