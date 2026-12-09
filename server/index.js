// Herzstein – Raumserver für „Krieg der Dörfer“ übers Internet.
//
// Der Server rechnet nichts vom Spiel. Er hält je Raum nur den Seed, die Sitze und die Liste der
// Züge in Reihenfolge. Jedes Gerät spielt diese Liste auf demselben Seed nach (core/VillageWar.kt)
// und kommt so zum selben Stand. Ein Zug wird nur angenommen, wenn er genau an die erwartete Stelle
// passt (index == Anzahl bisheriger Züge) – so können sich zwei Geräte nie überholen.
//
// Keine Abhängigkeiten, nur Node ≥ 18. Port aus SERVER_PORT (Pelican/Pterodactyl) oder PORT.

'use strict';
const http = require('http');
const crypto = require('crypto');

const PORT = Number(process.env.SERVER_PORT || process.env.PORT || 2530);
const MIN_SEATS = 2;
const MAX_SEATS = 12;
const MAX_ROOMS = 500;
const ROOM_IDLE_MS = 3 * 60 * 60 * 1000; // drei Stunden ohne Bewegung → Raum weg
const MAX_MOVES = 5000;
const MAX_BODY = 8 * 1024;
const CODE_CHARS = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789'; // ohne I, O, 0, 1
const MOVE_RE = /^(pick:[A-Z0-9_]+(,[A-Z0-9_]+){0,5}|attack:\d{1,2}|muster|recruit)$/;

const rooms = new Map();

function newCode() {
  for (let tries = 0; tries < 50; tries++) {
    let c = '';
    for (let i = 0; i < 5; i++) c += CODE_CHARS[crypto.randomInt(CODE_CHARS.length)];
    if (!rooms.has(c)) return c;
  }
  return null;
}

const token = () => crypto.randomBytes(16).toString('hex');
const cleanName = (n, fallback) => {
  const s = String(n ?? '').replace(/[\u0000-\u001f\u007f]/g, '').trim().slice(0, 20);
  return s || fallback;
};

/** Öffentliche Sicht auf einen Raum – ohne Tokens. */
function view(room, since) {
  const from = Math.max(0, Math.min(Number(since) || 0, room.moves.length));
  return {
    code: room.code,
    seed: room.seed,
    started: room.started,
    seats: room.seats.map((s, i) => ({ seat: i, name: s.name, ai: s.ai, taken: !!s.token, host: i === 0 })),
    since: from,
    total: room.moves.length,
    moves: room.moves.slice(from),
  };
}

function seatOf(room, tok) {
  if (typeof tok !== 'string' || !tok) return -1;
  return room.seats.findIndex((s) => s.token === tok);
}

function sweep() {
  const now = Date.now();
  for (const [code, r] of rooms) if (now - r.touched > ROOM_IDLE_MS) rooms.delete(code);
}
setInterval(sweep, 60 * 1000).unref();

// ------------------------------------------------------------------ Endpunkte

function createRoom(body) {
  sweep();
  if (rooms.size >= MAX_ROOMS) return [503, { error: 'server_full' }];
  const seats = Array.isArray(body.seats) ? body.seats : null;
  if (!seats || seats.length < MIN_SEATS || seats.length > MAX_SEATS) return [400, { error: 'seats' }];
  const code = newCode();
  if (!code) return [503, { error: 'no_code' }];
  const hostToken = token();
  const room = {
    code,
    // Der Seed muss in ein Kotlin-Long passen; 48 Bit reichen und bleiben in JS exakt.
    seed: crypto.randomInt(2 ** 47) * 2 + crypto.randomInt(2),
    started: false,
    touched: Date.now(),
    moves: [],
    seats: seats.map((s, i) => ({
      ai: i !== 0 && !!(s && s.ai), // Sitz 0 ist immer der Gastgeber
      name: i === 0 ? cleanName(body.name, 'Host') : (s && s.ai ? 'KI' : ''),
      token: i === 0 ? hostToken : null,
    })),
  };
  rooms.set(code, room);
  return [200, { token: hostToken, seat: 0, room: view(room, 0) }];
}

function join(room, body) {
  if (room.started) return [409, { error: 'started' }];
  const free = room.seats.findIndex((s) => !s.ai && !s.token);
  if (free < 0) return [409, { error: 'full' }];
  const t = token();
  room.seats[free].token = t;
  room.seats[free].name = cleanName(body.name, `Spieler ${free + 1}`);
  return [200, { token: t, seat: free, room: view(room, 0) }];
}

function start(room, body) {
  if (seatOf(room, body.token) !== 0) return [403, { error: 'host_only' }];
  if (!room.started) {
    // Freie Sitze übernimmt die KI, damit niemand warten muss.
    for (const s of room.seats) if (!s.ai && !s.token) { s.ai = true; s.name = 'KI'; }
    room.started = true;
  }
  return [200, { room: view(room, 0) }];
}

/** Gastgeber übergibt einen Sitz an die KI (z. B. wenn jemand die Verbindung verloren hat). */
function toAi(room, body) {
  if (seatOf(room, body.token) !== 0) return [403, { error: 'host_only' }];
  const seat = Number(body.seat);
  if (!Number.isInteger(seat) || seat <= 0 || seat >= room.seats.length) return [400, { error: 'seat' }];
  const s = room.seats[seat];
  s.ai = true; s.token = null; s.name = 'KI';
  return [200, { room: view(room, 0) }];
}

function move(room, body) {
  if (!room.started) return [409, { error: 'not_started' }];
  const seat = Number(body.seat);
  const index = Number(body.index);
  const m = String(body.move ?? '');
  if (!Number.isInteger(seat) || seat < 0 || seat >= room.seats.length) return [400, { error: 'seat' }];
  if (!MOVE_RE.test(m)) return [400, { error: 'move' }];
  const who = seatOf(room, body.token);
  // Eigener Sitz – oder der Gastgeber zieht für einen KI-Sitz.
  const allowed = who === seat || (who === 0 && room.seats[seat].ai);
  if (!allowed) return [403, { error: 'not_your_seat' }];
  if (index !== room.moves.length) return [409, { error: 'out_of_order', total: room.moves.length }];
  if (room.moves.length >= MAX_MOVES) return [409, { error: 'too_long' }];
  room.moves.push({ seat, move: m });
  return [200, { total: room.moves.length }];
}

// ------------------------------------------------------------------ HTTP

function send(res, status, obj) {
  const data = JSON.stringify(obj);
  res.writeHead(status, {
    'Content-Type': 'application/json; charset=utf-8',
    'Content-Length': Buffer.byteLength(data),
    'Cache-Control': 'no-store',
    'Access-Control-Allow-Origin': '*',
  });
  res.end(data);
}

function readBody(req) {
  return new Promise((resolve, reject) => {
    let size = 0;
    const chunks = [];
    req.on('data', (c) => {
      size += c.length;
      if (size > MAX_BODY) { reject(new Error('too_large')); req.destroy(); return; }
      chunks.push(c);
    });
    req.on('end', () => {
      if (!chunks.length) return resolve({});
      try { resolve(JSON.parse(Buffer.concat(chunks).toString('utf8'))); } catch { reject(new Error('bad_json')); }
    });
    req.on('error', reject);
  });
}

const server = http.createServer(async (req, res) => {
  try {
    const url = new URL(req.url, 'http://x');
    const parts = url.pathname.split('/').filter(Boolean);
    if (req.method === 'OPTIONS') {
      res.writeHead(204, { 'Access-Control-Allow-Origin': '*', 'Access-Control-Allow-Headers': 'Content-Type', 'Access-Control-Allow-Methods': 'GET, POST' });
      return res.end();
    }
    if (req.method === 'GET' && (parts.length === 0 || parts[0] === 'health')) {
      return send(res, 200, { ok: true, game: 'herzstein', rooms: rooms.size, version: 1 });
    }
    if (parts[0] !== 'rooms') return send(res, 404, { error: 'not_found' });

    if (parts.length === 1 && req.method === 'POST') {
      const [s, o] = createRoom(await readBody(req));
      return send(res, s, o);
    }
    const room = rooms.get(String(parts[1] || '').toUpperCase());
    if (!room) return send(res, 404, { error: 'no_room' });
    room.touched = Date.now();

    if (parts.length === 2 && req.method === 'GET') return send(res, 200, view(room, url.searchParams.get('since')));
    if (parts.length === 3 && req.method === 'POST') {
      const body = await readBody(req);
      const handler = { join, start, ai: toAi, move }[parts[2]];
      if (!handler) return send(res, 404, { error: 'not_found' });
      const [s, o] = handler(room, body);
      return send(res, s, o);
    }
    return send(res, 405, { error: 'method' });
  } catch (e) {
    return send(res, 400, { error: e.message || 'bad_request' });
  }
});

if (require.main === module) {
  server.listen(PORT, '0.0.0.0', () => console.log(`Herzstein room server on port ${PORT}`));
}

module.exports = { server, rooms };
