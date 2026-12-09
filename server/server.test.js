'use strict';
const test = require('node:test');
const assert = require('node:assert');
const { server } = require('./index.js');

async function withServer(fn) {
  await new Promise((r) => server.listen(0, '127.0.0.1', r));
  const base = `http://127.0.0.1:${server.address().port}`;
  const call = async (method, path, body) => {
    const res = await fetch(base + path, { method, headers: { 'Content-Type': 'application/json' }, body: body ? JSON.stringify(body) : undefined });
    return [res.status, await res.json()];
  };
  try { await fn(call); } finally { await new Promise((r) => server.close(r)); }
}

test('Raum erstellen, beitreten, starten, Züge in Reihenfolge', () => withServer(async (call) => {
  let [s, host] = await call('POST', '/rooms', { name: 'Tay', seats: [{}, {}, { ai: true }, {}] });
  assert.equal(s, 200);
  const code = host.room.code;
  assert.match(code, /^[A-Z2-9]{5}$/);
  assert.equal(host.room.seats[2].ai, true);

  let [s2, guest] = await call('POST', `/rooms/${code.toLowerCase()}/join`, { name: 'Mia' });
  assert.equal(s2, 200);
  assert.equal(guest.seat, 1);

  // Gast darf nicht starten, Züge vor dem Start gehen nicht.
  assert.equal((await call('POST', `/rooms/${code}/start`, { token: guest.token }))[0], 403);
  assert.equal((await call('POST', `/rooms/${code}/move`, { token: host.token, seat: 0, index: 0, move: 'muster' }))[0], 409);

  const [, started] = await call('POST', `/rooms/${code}/start`, { token: host.token });
  assert.equal(started.room.started, true);
  assert.equal(started.room.seats[3].ai, true, 'freier Sitz wird KI');
  assert.equal((await call('POST', `/rooms/${code}/join`, { name: 'Zu spät' }))[0], 409);

  assert.equal((await call('POST', `/rooms/${code}/move`, { token: host.token, seat: 0, index: 0, move: 'pick:A,B,C' }))[0], 200);
  // Falsche Stelle, fremder Sitz, Unsinn.
  assert.equal((await call('POST', `/rooms/${code}/move`, { token: guest.token, seat: 1, index: 0, move: 'muster' }))[0], 409);
  assert.equal((await call('POST', `/rooms/${code}/move`, { token: guest.token, seat: 0, index: 1, move: 'muster' }))[0], 403);
  assert.equal((await call('POST', `/rooms/${code}/move`, { token: guest.token, seat: 1, index: 1, move: 'rm -rf' }))[0], 400);
  assert.equal((await call('POST', `/rooms/${code}/move`, { token: guest.token, seat: 1, index: 1, move: 'attack:2' }))[0], 200);
  // Gastgeber zieht für die KI, Gast nicht.
  assert.equal((await call('POST', `/rooms/${code}/move`, { token: guest.token, seat: 2, index: 2, move: 'muster' }))[0], 403);
  assert.equal((await call('POST', `/rooms/${code}/move`, { token: host.token, seat: 2, index: 2, move: 'muster' }))[0], 200);

  const [, v] = await call('GET', `/rooms/${code}?since=1`);
  assert.equal(v.total, 3);
  assert.deepEqual(v.moves, [{ seat: 1, move: 'attack:2' }, { seat: 2, move: 'muster' }]);
  assert.ok(!JSON.stringify(v).includes(host.token), 'keine Tokens nach außen');

  // Gastgeber übergibt den Gast an die KI.
  const [, after] = await call('POST', `/rooms/${code}/ai`, { token: host.token, seat: 1 });
  assert.equal(after.room.seats[1].ai, true);
  assert.equal((await call('POST', `/rooms/${code}/move`, { token: guest.token, seat: 1, index: 3, move: 'muster' }))[0], 403);
}));

test('Ungültige Räume', () => withServer(async (call) => {
  assert.equal((await call('POST', '/rooms', { seats: [{}] }))[0], 400);
  assert.equal((await call('POST', '/rooms', { seats: new Array(13).fill({}) }))[0], 400);
  assert.equal((await call('GET', '/rooms/ZZZZZ'))[0], 404);
  assert.equal((await call('GET', '/health'))[1].ok, true);
}));
