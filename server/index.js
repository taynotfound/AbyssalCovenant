// Velthar: Battle of the Dungeons – Raumserver für „Krieg der Dörfer“ übers Internet.
//
// Der Server rechnet nichts vom Spiel. Er hält je Raum nur Seed, Regeln, Sitze und die Liste der
// Züge in Reihenfolge. Jedes Gerät spielt diese Liste auf demselben Seed nach (core/VillageWar.kt)
// und kommt so zum selben Stand. Ein Zug wird nur angenommen, wenn er genau an die erwartete Stelle
// passt (index == Anzahl bisheriger Züge) – so können sich zwei Geräte nie überholen.
//
// Wer darf einen Zug schicken?
//  - der Inhaber des Sitzes,
//  - jeder Mitspieler für einen KI-Sitz (die KI ist deterministisch, alle rechnen denselben Zug),
//  - jeder Mitspieler für einen beliebigen Sitz, wenn die Zugzeit abgelaufen ist (die KI zieht dann).
// Ein Zug für den falschen Sitz ist harmlos: Alle Geräte verwerfen ihn beim Nachspielen gleich.
//
// Räume und Rangliste liegen in data/*.json und überstehen einen Neustart.
// Keine Abhängigkeiten, nur Node ≥ 18. Port aus SERVER_PORT (Pelican/Pterodactyl) oder PORT.
// TRUST_PROXY=1 nur hinter einem eigenen Reverse-Proxy setzen: Dann zählt für die Anfragebremse die letzte
// Adresse aus X-Forwarded-For statt der Verbindung selbst.
// Optional: NTFY_URL (z. B. https://ntfy.example.com) und NTFY_TOKEN für „Du bist dran“-Nachrichten.
// Optional: FEEDBACK_WEBHOOK (Discord) für die Feedback-Box der App. Die Adresse ist geheim und gehört nie ins Repo.

'use strict';
const http = require('http');
const crypto = require('crypto');
const fs = require('fs');
const path = require('path');

// Optional config.json neben dieser Datei (für Hoster ohne eigene Umgebungsvariablen):
// { "ntfyUrl": "https://ntfy.example.com", "ntfyToken": "tk_…", "feedbackWebhook": "https://discord.com/api/webhooks/…" }
const CONFIG = (() => { try { return JSON.parse(fs.readFileSync(path.join(__dirname, 'config.json'), 'utf8')); } catch { return {}; } })();
const PORT = Number(process.env.SERVER_PORT || process.env.PORT || 2530);
const DATA_DIR = process.env.DATA_DIR || path.join(__dirname, 'data');
const NTFY_URL = (process.env.NTFY_URL || CONFIG.ntfyUrl || '').replace(/\/+$/, '');
const NTFY_TOKEN = process.env.NTFY_TOKEN || CONFIG.ntfyToken || '';
const FEEDBACK_WEBHOOK = process.env.FEEDBACK_WEBHOOK || CONFIG.feedbackWebhook || '';
const TRUST_PROXY = /^(1|true|yes|on)$/i.test(process.env.TRUST_PROXY || '');
const MIN_SEATS = 2;
const MAX_SEATS = 12;
const MAX_ROOMS = 500;
const UNSTARTED_IDLE_MS = 30 * 60 * 1000; // nie gestartet und niemand mehr in der Lobby → Raum weg, egal welche Zugzeit
const ROOM_IDLE_MS = 3 * 60 * 60 * 1000; // drei Stunden ohne Bewegung → Raum weg
const ASYNC_IDLE_MS = 14 * 24 * 60 * 60 * 1000; // Fernpartien: zwei Wochen
const MAX_MOVES = 5000;
const MAX_CHAT = 200;
const MAX_BODY = 8 * 1024;
const TURN_CHOICES = [0, 60, 120, 300, 3600, 86400]; // Sekunden; 0 = ohne Zeitlimit
const CODE_CHARS = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789'; // ohne I, O, 0, 1
const MOVE_RE = /^(pick:[A-Za-z0-9_]+(,[A-Za-z0-9_]+){0,5}|attack:\d{1,2}|pact:\d{1,2}|muster|recruit)$/;
const RULES_RE = /^[a-z]+=\d(,[a-z]+=\d){0,7}$/;
const ELO_K = 24;
const AI_NAME = 'KI';
const MAX_BOARD = 5000; // so viele Namen behält die Rangliste; am längsten Untätige fallen heraus
const FOREIGN_MOVES = 400; // so viele Züge am Stück darf ein Gerät für fremde Sitze schicken; ein ganzer KI-Krieg hat höchstens etwa 130

let rooms = new Map();
let board = new Map(); // Name → { rating, games, wins, last } – eine Map, damit auch „__proto__“ nur ein Name ist

// ------------------------------------------------------------------ Speichern

function load() {
  try {
    const raw = JSON.parse(fs.readFileSync(path.join(DATA_DIR, 'rooms.json'), 'utf8'));
    rooms = new Map(raw.map((r) => [r.code, r]));
  } catch { /* noch nichts gespeichert */ }
  board = new Map();
  try {
    const raw = JSON.parse(fs.readFileSync(path.join(DATA_DIR, 'leaderboard.json'), 'utf8')) || {};
    const num = (v, d) => (Number.isFinite(v) ? v : d);
    for (const [name, e] of Object.entries(raw)) {
      if (!e || typeof e !== 'object') continue;
      board.set(name, { rating: num(e.rating, 1000), games: num(e.games, 0), wins: num(e.wins, 0), last: num(e.last, 0) });
    }
  } catch { /* noch keine Rangliste */ }
}
/** Rangliste als einfaches Objekt; fromEntries legt auch „__proto__“ als gewöhnliches Feld an. */
const boardJson = () => JSON.stringify(Object.fromEntries(board));

let saveTimer = null;
function save() {
  if (saveTimer) return;
  saveTimer = setTimeout(() => {
    saveTimer = null;
    try {
      fs.mkdirSync(DATA_DIR, { recursive: true });
      writeAtomic('rooms.json', JSON.stringify([...rooms.values()]));
      writeAtomic('leaderboard.json', boardJson());
    } catch (e) { console.error('save failed:', e.message); }
  }, 500);
  saveTimer.unref?.();
}
function writeAtomic(name, data) {
  const file = path.join(DATA_DIR, name);
  fs.writeFileSync(file + '.tmp', data);
  fs.renameSync(file + '.tmp', file);
}
function flush() {
  if (saveTimer) { clearTimeout(saveTimer); saveTimer = null; }
  try {
    fs.mkdirSync(DATA_DIR, { recursive: true });
    writeAtomic('rooms.json', JSON.stringify([...rooms.values()]));
    writeAtomic('leaderboard.json', boardJson());
  } catch (e) { console.error('save failed:', e.message); }
}

// ------------------------------------------------------------------ Anfragebremse
//
// Je Adresse ein Satz Eimer, nur im Speicher. Die App fragt im Dörferkrieg alle 1,2 s, als Koop-Gastgeber alle
// 1,5 s, als Mitwächter jede Sekunde und im PvP alle 2 s an, dazu Befehle beim Ziehen über die Karte (kurz bis
// etwa 20 je Sekunde und Mitwächter). 60/s mit 1200 Vorrat reichen also für Dutzende Spieler hinter einem Anschluss.
const LIMITS = {
  all: { burst: 1200, perSec: 60 }, // jede Anfrage
  create: { burst: 20, perSec: 1 / 10 }, // Räume, Koop- und PvP-Partien eröffnen
  miss: { burst: 30, perSec: 1 / 10 }, // unbekannte Codes (Raten)
};
const MAX_CLIENTS = 10000; // so viele Adressen merkt sich die Bremse höchstens
const LIVE_PER_ADDR = { rooms: 30, coop: 12, pvp: 12 }; // gleichzeitig offene Partien je Adresse
let clients = new Map(); // Adresse → { all, create, miss }, am längsten Untätige zuerst
let origin = new WeakMap(); // Raum → Adresse, die ihn eröffnet hat (nie gespeichert)
let known = new WeakMap(); // Raum → Adressen, die den Code schon kannten
let pace = new WeakMap(); // Sitz → Eimer für Züge und Nachrichten
let foreignRun = new WeakMap(); // Raum → { seat, count }: Züge am Stück für fremde Sitze

const bucket = (l) => ({ tokens: l.burst, at: Date.now() });
function refill(b, l) {
  const now = Date.now();
  b.tokens = Math.min(l.burst, b.tokens + Math.max(0, now - b.at) / 1000 * l.perSec);
  b.at = now;
  return b.tokens >= 1;
}
function take(b, l) {
  if (!refill(b, l)) return false;
  b.tokens--;
  return true;
}

/** Adresse des Absenders; bei IPv6 zählt das /64-Netz, denn das gehört in der Regel einem Anschluss. */
function addressOf(req) {
  let a = req.socket.remoteAddress || '';
  if (TRUST_PROXY) a = String(req.headers['x-forwarded-for'] || '').split(',').pop().trim().slice(0, 64) || a;
  a = a.replace(/^::ffff:(?=\d+\.)/i, '');
  if (!a.includes(':')) return a;
  const [head, tail] = a.split('::');
  const left = head ? head.split(':') : [];
  const right = tail ? tail.split(':') : [];
  const full = tail === undefined ? left : [...left, ...new Array(Math.max(0, 8 - left.length - right.length)).fill('0'), ...right];
  return full.slice(0, 4).map((h) => h.replace(/^0+(?=.)/, '').toLowerCase()).join(':') + '::/64';
}

function clientOf(addr) {
  let c = clients.get(addr);
  if (c) clients.delete(addr); // ans Ende der Reihe
  else {
    c = { all: bucket(LIMITS.all), create: bucket(LIMITS.create), miss: bucket(LIMITS.miss) };
    if (clients.size >= MAX_CLIENTS) clients.delete(clients.keys().next().value);
  }
  clients.set(addr, c);
  return c;
}

/** Einmaliger Hinweis für den Betreiber: Gebremst wird eine interne Adresse, vermutlich steckt ein Proxy davor. */
let warnedInternal = false;
function limited(addr) {
  if (!warnedInternal && /^(10\.|127\.|192\.168\.|172\.(1[6-9]|2\d|3[01])\.)/.test(addr)) {
    warnedInternal = true;
    console.warn('rate limit hit by an internal address: if a proxy hides the players\' addresses, they share one limit (see TRUST_PROXY)');
  }
  return [429, { error: 'rate_limited' }];
}

/** Vergisst Adressen, deren Eimer längst wieder voll sind. */
function sweepClients() {
  const now = Date.now();
  for (const [a, c] of clients) if (now - c.all.at > 10 * 60 * 1000) clients.delete(a);
}

/** Fehler, wenn [addr] gerade keine weitere Partie eröffnen darf, sonst null. */
function mayCreate(addr, map, kind) {
  if (!take(clientOf(addr).create, LIMITS.create)) return limited(addr);
  let live = 0;
  for (const r of map.values()) if (!r.result && !r.closed && origin.get(r) === addr) live++;
  return live >= LIVE_PER_ADDR[kind] ? [429, { error: 'too_many_rooms' }] : null;
}

function remember(room, addr) {
  let set = known.get(room);
  if (!set) known.set(room, set = new Set());
  if (set.size < 200) set.add(addr);
}

/**
 * Partie zu einem Code, oder die fertige Fehlerantwort. Wer zu viele falsche Codes schickt, bekommt für jeden
 * ihm neuen Code 429, ob es ihn gibt oder nicht. Partien, die von dieser Adresse schon liefen, bleiben erreichbar.
 */
function find(map, code, addr) {
  const room = map.get(String(code || '').toUpperCase());
  if (room && known.get(room)?.has(addr)) return [room, null];
  const miss = clientOf(addr).miss;
  if (!refill(miss, LIMITS.miss)) return [null, limited(addr)];
  if (!room) { miss.tokens--; return [null, [404, { error: 'no_room' }]]; }
  remember(room, addr);
  return [room, null];
}

function paceOf(seat) {
  let p = pace.get(seat);
  if (!p) pace.set(seat, p = { move: bucket(MOVE_PACE), push: bucket(PUSH_PACE) });
  return p;
}

// ------------------------------------------------------------------ Hilfen

function newCode() {
  for (let tries = 0; tries < 50; tries++) {
    let c = '';
    for (let i = 0; i < 5; i++) c += CODE_CHARS[crypto.randomInt(CODE_CHARS.length)];
    if (!rooms.has(c)) return c;
  }
  return null;
}

const token = () => crypto.randomBytes(16).toString('hex');
const clean = (n, max) => String(n ?? '').replace(/[\u0000-\u001f\u007f]/g, '').trim().slice(0, max);
const cleanName = (n, fallback) => clean(n, 20) || fallback;
const isAsync = (room) => room.turnSeconds >= 3600;

/** Öffentliche Sicht auf einen Raum – ohne Tokens und ohne Benachrichtigungs-Themen. */
function view(room, since, chatSince) {
  const from = Math.max(0, Math.min(Number(since) || 0, room.moves.length));
  const cFrom = Math.max(0, Math.min(Number(chatSince) || 0, room.chat.length));
  const now = Date.now();
  return {
    code: room.code,
    seed: room.seed,
    rules: room.rules,
    title: room.title,
    public: room.public,
    turnSeconds: room.turnSeconds,
    started: room.started,
    finished: !!room.result,
    seats: room.seats.map((s, i) => ({ seat: i, name: s.name, ai: s.ai, taken: !!s.token, host: i === 0 })),
    since: from,
    total: room.moves.length,
    moves: room.moves.slice(from),
    chatSince: cFrom,
    chatTotal: room.chat.length,
    chat: room.chat.slice(cFrom),
    // Restzeit des laufenden Zuges in Sekunden (null ohne Zeitlimit).
    timeLeft: room.started && room.turnSeconds > 0 && !room.result
      ? Math.max(0, Math.round((room.lastMoveAt + room.turnSeconds * 1000 - now) / 1000)) : null,
  };
}

function seatOf(room, tok) {
  if (typeof tok !== 'string' || !tok) return -1;
  return room.seats.findIndex((s) => s.token === tok);
}

/** Wann zuletzt jemand in die Lobby eines noch nicht gestarteten Raums geschaut hat (nur im Speicher). */
let seen = new WeakMap();

function sweep() {
  const now = Date.now();
  let changed = false;
  for (const [code, r] of rooms) {
    const idle = now - r.touched;
    // Die lange Frist der Fernpartien gilt erst ab dem Start. Eine Lobby, die noch jemand offen hat, bleibt stehen.
    const gone = idle > (isAsync(r) ? ASYNC_IDLE_MS : ROOM_IDLE_MS)
      || (!r.started && Math.min(idle, now - (seen.get(r) || 0)) > UNSTARTED_IDLE_MS);
    if (gone) { rooms.delete(code); changed = true; }
  }
  if (changed) save();
}

function notify(room, seat, text) {
  const s = room.seats[seat];
  if (!NTFY_URL || !s || s.ai || !s.token || !s.topic) return;
  if (!take(paceOf(s).push, PUSH_PACE)) return;
  const headers = { Title: `Velthar · ${room.code}`, Tags: 'crossed_swords', Click: `herzstein://room/${room.code}` };
  if (NTFY_TOKEN) headers.Authorization = `Bearer ${NTFY_TOKEN}`;
  fetch(`${NTFY_URL}/${s.topic}`, { method: 'POST', body: text, headers }).catch(() => {});
}

// ------------------------------------------------------------------ Endpunkte

function createRoom(body, addr) {
  sweep();
  if (rooms.size >= MAX_ROOMS) return [503, { error: 'server_full' }];
  const seats = Array.isArray(body.seats) ? body.seats : null;
  if (!seats || seats.length < MIN_SEATS || seats.length > MAX_SEATS) return [400, { error: 'seats' }];
  const rules = String(body.rules ?? '');
  if (rules && !RULES_RE.test(rules)) return [400, { error: 'rules' }];
  const turnSeconds = TURN_CHOICES.includes(Number(body.turnSeconds)) ? Number(body.turnSeconds) : 0;
  const denied = mayCreate(addr, rooms, 'rooms');
  if (denied) return denied;
  const code = newCode();
  if (!code) return [503, { error: 'no_code' }];
  const hostToken = token();
  const now = Date.now();
  const hostName = cleanName(body.name, 'Host');
  const room = {
    code,
    // Der Seed muss in ein Kotlin-Long passen; 48 Bit reichen und bleiben in JS exakt.
    seed: crypto.randomInt(2 ** 47) * 2 + crypto.randomInt(2),
    rules,
    title: clean(body.title, 32) || `${hostName}s Krieg`,
    public: !!body.public,
    turnSeconds,
    started: false,
    created: now,
    touched: now,
    lastMoveAt: now,
    moves: [],
    chat: [],
    result: null,
    seats: seats.map((s, i) => ({
      ai: i !== 0 && !!(s && s.ai), // Sitz 0 ist immer der Gastgeber
      name: i === 0 ? hostName : (s && s.ai ? AI_NAME : ''),
      token: i === 0 ? hostToken : null,
      topic: i === 0 ? `herzstein-${token()}` : null,
    })),
  };
  rooms.set(code, room);
  origin.set(room, addr);
  remember(room, addr);
  save();
  return [200, { token: hostToken, seat: 0, topic: room.seats[0].topic, ntfy: NTFY_URL || null, room: view(room, 0, 0) }];
}

function join(room, body) {
  if (room.started) return [409, { error: 'started' }];
  const free = room.seats.findIndex((s) => !s.ai && !s.token);
  if (free < 0) return [409, { error: 'full' }];
  const t = token();
  const s = room.seats[free];
  s.token = t;
  s.name = cleanName(body.name, `Spieler ${free + 1}`);
  s.topic = `herzstein-${token()}`;
  return [200, { token: t, seat: free, topic: s.topic, ntfy: NTFY_URL || null, room: view(room, 0, 0) }];
}

/** Eigener Sitz zu einem Token – für „Zurück in Raum“ nach einem Neustart der App. */
function me(room, body) {
  const seat = seatOf(room, body.token);
  if (seat < 0) return [403, { error: 'not_in_room' }];
  return [200, { token: body.token, seat, topic: room.seats[seat].topic, ntfy: NTFY_URL || null, room: view(room, 0, 0) }];
}

function start(room, body) {
  if (seatOf(room, body.token) !== 0) return [403, { error: 'host_only' }];
  if (!room.started) {
    // Freie Sitze übernimmt die KI, damit niemand warten muss.
    for (const s of room.seats) if (!s.ai && !s.token) { s.ai = true; s.name = AI_NAME; }
    room.started = true;
    room.lastMoveAt = Date.now();
  }
  return [200, { room: view(room, 0, 0) }];
}

/** Gastgeber übergibt einen Sitz an die KI (z. B. wenn jemand die Verbindung verloren hat). */
function toAi(room, body) {
  if (seatOf(room, body.token) !== 0) return [403, { error: 'host_only' }];
  const seat = Number(body.seat);
  if (!Number.isInteger(seat) || seat <= 0 || seat >= room.seats.length) return [400, { error: 'seat' }];
  const s = room.seats[seat];
  s.ai = true; s.token = null; s.name = AI_NAME; s.topic = null;
  return [200, { room: view(room, 0, 0) }];
}

// Eigene Züge und Züge für die KI: Die App wartet vor jedem KI-Zug mindestens 0,6 s, 3/s sind also nie zu wenig,
// und der Vorrat reicht allein schon für einen ganzen Krieg.
const MOVE_PACE = { burst: 200, perSec: 3 };
// Höchstens vier Nachrichten am Stück je Sitz, danach eine je 15 s. Wer weg ist, zieht nicht und braucht keine zweite.
const PUSH_PACE = { burst: 4, perSec: 1 / 15 };

function move(room, body) {
  if (!room.started) return [409, { error: 'not_started' }];
  if (room.result) return [409, { error: 'finished' }];
  const seat = Number(body.seat);
  const index = Number(body.index);
  const m = String(body.move ?? '');
  if (!Number.isInteger(seat) || seat < 0 || seat >= room.seats.length) return [400, { error: 'seat' }];
  if (!MOVE_RE.test(m)) return [400, { error: 'move' }];
  const who = seatOf(room, body.token);
  if (who < 0) return [403, { error: 'not_your_seat' }];
  const timedOut = room.turnSeconds > 0 && Date.now() - room.lastMoveAt >= room.turnSeconds * 1000;
  const allowed = who === seat || room.seats[seat].ai || timedOut;
  if (!allowed) return [403, { error: 'not_your_seat' }];
  if (index !== room.moves.length) return [409, { error: 'out_of_order', total: room.moves.length }];
  if (room.moves.length >= MAX_MOVES) return [409, { error: 'too_long' }];
  if (!take(paceOf(room.seats[who]).move, MOVE_PACE)) return [429, { error: 'rate_limited' }];
  const run = foreignRun.get(room);
  const count = who === seat ? 0 : (run && run.seat === who ? run.count : 0) + 1;
  if (count > FOREIGN_MOVES) return [429, { error: 'rate_limited' }];
  foreignRun.set(room, { seat: who, count });
  // Züge für fremde Sitze sind gekennzeichnet: Neuere Apps rechnen sie selbst aus, statt dem Absender zu glauben.
  const entry = { seat, move: m };
  if (room.seats[seat].ai) entry.ai = true;
  else if (who !== seat) entry.timeout = true;
  room.moves.push(entry);
  room.lastMoveAt = Date.now();
  // Wer jetzt dran ist, weiß nur das Spiel – das Gerät sagt es mit.
  const next = Number(body.next);
  if (Number.isInteger(next) && next >= 0 && next < room.seats.length && next !== who) {
    notify(room, next, `Du bist am Zug im Krieg „${room.title}“.`);
  }
  return [200, { total: room.moves.length }];
}

function chat(room, body) {
  const who = seatOf(room, body.token);
  if (who < 0) return [403, { error: 'not_in_room' }];
  const text = clean(body.text, 140);
  if (!text) return [400, { error: 'empty' }];
  room.chat.push({ seat: who, name: room.seats[who].name, text, t: Date.now() });
  if (room.chat.length > MAX_CHAT) room.chat.splice(0, room.chat.length - MAX_CHAT);
  return [200, { chatTotal: room.chat.length }];
}

/**
 * Ergebnis melden: Reihenfolge der Sitze vom Sieger abwärts. Jedes Gerät kennt dasselbe Ergebnis. Gewertet wird
 * erst, wenn alle Menschen am Tisch dieselbe Reihenfolge melden oder eine Mehrheit von mindestens zweien – nie
 * nach einer einzelnen Meldung und nie in Räumen mit nur einem Menschen. Elo nach Namen, die KI zählt als ein Spieler.
 */
function result(room, body) {
  const who = seatOf(room, body.token);
  if (who < 0) return [403, { error: 'not_in_room' }];
  if (room.result) return [200, { already: true, leaderboard: top(20) }];
  const order = Array.isArray(body.order) ? body.order.map(Number) : [];
  const n = room.seats.length;
  if (order.length !== n || new Set(order).size !== n || order.some((x) => !Number.isInteger(x) || x < 0 || x >= n)) {
    return [400, { error: 'order' }];
  }
  if (room.moves.length < n * 2) return [409, { error: 'too_short' }];
  if (!Array.isArray(room.reports)) room.reports = []; // Sitz → gemeldete Reihenfolge
  room.reports[who] = order;
  const humans = room.seats.flatMap((s, i) => (s.token ? [i] : []));
  const said = humans.map((i) => room.reports[i]?.join()).filter(Boolean);
  const same = said.filter((o) => o === order.join()).length;
  const agreed = humans.length >= 2 && same >= 2 && same * 2 > humans.length;
  if (agreed) rate(order.map((s) => (room.seats[s].ai ? AI_NAME : room.seats[s].name)));
  // Beendet ist der Krieg auch ohne Wertung, sobald alle gemeldet haben.
  if (agreed || said.length === humans.length) {
    room.result = { order, at: Date.now(), rated: agreed };
    delete room.reports;
    return [200, { leaderboard: top(20) }];
  }
  return [200, { pending: true, leaderboard: top(20) }];
}

function entry(name) {
  let e = board.get(name);
  if (!e) board.set(name, e = { rating: 1000, games: 0, wins: 0, last: 0 });
  return e;
}

/** Mehrspieler-Elo: jeder gegen jeden, der Höherplatzierte gewinnt das Paar. */
function rate(names) {
  const distinct = [...new Set(names)];
  if (distinct.length < 2 || distinct.every((n) => n === AI_NAME)) return;
  const delta = new Map(distinct.map((n) => [n, 0]));
  for (let i = 0; i < names.length; i++) {
    for (let j = i + 1; j < names.length; j++) {
      const a = names[i]; const b = names[j];
      if (a === b) continue;
      const ra = entry(a).rating; const rb = entry(b).rating;
      const ea = 1 / (1 + 10 ** ((rb - ra) / 400));
      const k = ELO_K / (names.length - 1);
      delta.set(a, delta.get(a) + k * (1 - ea));
      delta.set(b, delta.get(b) - k * (1 - ea));
    }
  }
  for (const n of distinct) {
    const e = entry(n);
    e.rating = Math.round(e.rating + delta.get(n));
    e.games++;
    e.last = Date.now();
  }
  entry(names[0]).wins++;
  pruneBoard();
}

/** Hält die Rangliste klein: Die am längsten Untätigen fallen heraus, die KI bleibt. */
function pruneBoard() {
  if (board.size <= MAX_BOARD) return;
  [...board].filter(([n]) => n !== AI_NAME)
    .sort(([, a], [, b]) => a.last - b.last || a.games - b.games)
    .slice(0, board.size - MAX_BOARD)
    .forEach(([n]) => board.delete(n));
}

function top(limit) {
  return [...board]
    .filter(([n]) => n !== AI_NAME)
    .map(([name, e]) => ({ name, rating: e.rating, games: e.games, wins: e.wins }))
    .sort((a, b) => b.rating - a.rating || b.wins - a.wins)
    .slice(0, limit);
}

/** Offene öffentliche Räume zum Beitreten und laufende öffentliche Kriege zum Zuschauen. */
function lobby() {
  sweep();
  const list = [];
  for (const r of rooms.values()) {
    if (!r.public || r.result || r.reports) continue; // mit der ersten Meldung ist der Krieg vorbei
    list.push({
      code: r.code,
      title: r.title,
      started: r.started,
      seats: r.seats.length,
      free: r.started ? 0 : r.seats.filter((s) => !s.ai && !s.token).length,
      humans: r.seats.filter((s) => s.token).length,
      turnSeconds: r.turnSeconds,
      rules: r.rules,
      moves: r.moves.length,
    });
  }
  list.sort((a, b) => (a.started - b.started) || (b.free - a.free) || (b.humans - a.humans));
  return [200, { rooms: list.slice(0, 50) }];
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

/** Fehler, der als Antwort an den Absender geht. */
class Reject extends Error {
  constructor(status, code) { super(code); this.status = status; }
}

function readBody(req, limit = MAX_BODY) {
  return new Promise((resolve, reject) => {
    let size = 0;
    const chunks = [];
    req.on('data', (c) => {
      size += c.length;
      if (size <= limit) { chunks.push(c); return; }
      // Zu groß: den Rest verwerfen, damit die Antwort noch ankommt. Ganz Unverschämte werden getrennt.
      chunks.length = 0;
      if (size > limit + DISCARD) { reject(new Reject(413, 'too_large')); req.destroy(); }
    });
    req.on('end', () => {
      if (size > limit) return reject(new Reject(413, 'too_large'));
      if (!chunks.length) return resolve({});
      let body;
      try { body = JSON.parse(Buffer.concat(chunks).toString('utf8')); } catch { return reject(new Reject(400, 'bad_json')); }
      if (!body || typeof body !== 'object' || Array.isArray(body)) return reject(new Reject(400, 'bad_json'));
      resolve(body);
    });
    req.on('error', () => reject(new Reject(400, 'aborted')));
    req.on('close', () => reject(new Reject(400, 'aborted'))); // wirkt nur, wenn noch nichts entschieden ist
  });
}
const DISCARD = 2 * 1024 * 1024;

function parseUrl(req) {
  try { return new URL(req.url, 'http://x'); } catch { throw new Reject(400, 'bad_url'); }
}

// Maps statt Objekte: „toString“ oder „constructor“ sind so keine Endpunkte.
const ROOM_ROUTES = new Map(Object.entries({ join, me, start, ai: toAi, move, chat, result }));

const server = http.createServer(async (req, res) => {
  try {
    const addr = addressOf(req);
    if (!take(clientOf(addr).all, LIMITS.all)) return send(res, ...limited(addr));
    const url = parseUrl(req);
    const parts = url.pathname.split('/').filter(Boolean);
    if (req.method === 'OPTIONS') {
      res.writeHead(204, { 'Access-Control-Allow-Origin': '*', 'Access-Control-Allow-Headers': 'Content-Type, X-Token', 'Access-Control-Allow-Methods': 'GET, POST' });
      return res.end();
    }
    if (req.method === 'GET' && (parts.length === 0 || parts[0] === 'health')) {
      return send(res, 200, { ok: true, game: 'herzstein', rooms: rooms.size, coop: coops.size, pvp: pvps.size, queue: waiting().length, version: 6, ntfy: NTFY_URL || null, feedback: !!FEEDBACK_WEBHOOK });
    }
    if (req.method === 'GET' && parts[0] === 'leaderboard') return send(res, 200, { leaderboard: top(50) });
    // await, damit Fehler aus den Unterwegen unten im catch landen
    if (parts[0] === 'feedback') return await feedbackRoute(req, res, parts, addr);
    if (parts[0] === 'coop') return await coopRoute(req, res, parts, url, addr);
    if (parts[0] === 'pvp') return await pvpRoute(req, res, parts, url, addr);
    if (parts[0] === 'match') return await matchRoute(req, res, parts, addr);
    if (parts[0] !== 'rooms') return send(res, 404, { error: 'not_found' });

    if (parts.length === 1 && req.method === 'GET') { const [s, o] = lobby(); return send(res, s, o); }
    if (parts.length === 1 && req.method === 'POST') {
      const [s, o] = createRoom(await readBody(req), addr);
      return send(res, s, o);
    }
    const [room, missing] = find(rooms, parts[1], addr);
    if (!room) return send(res, ...missing);

    if (parts.length === 2 && req.method === 'GET') {
      if (!room.started) seen.set(room, Date.now());
      return send(res, 200, view(room, url.searchParams.get('since'), url.searchParams.get('chat')));
    }
    if (parts.length === 3 && req.method === 'POST') {
      const body = await readBody(req);
      const handler = ROOM_ROUTES.get(parts[2]);
      if (!handler) return send(res, 404, { error: 'not_found' });
      const [s, o] = handler(room, body);
      if (s === 200) { room.touched = Date.now(); save(); }
      return send(res, s, o);
    }
    return send(res, 405, { error: 'method' });
  } catch (e) {
    if (!(e instanceof Reject)) console.error('request failed:', e);
    if (res.headersSent) return res.destroy();
    return e instanceof Reject ? send(res, e.status, { error: e.message }) : send(res, 500, { error: 'internal' });
  }
});

// ---------------------------------------------------------------------------
// Koop-Kampagne: Der Gastgeber simuliert und lädt regelmäßig einen Spielstand hoch,
// Mitwächter sehen ihn und schicken Kartenbefehle, die der Gastgeber ausführt.
// Nur im Speicher – ein Neustart beendet laufende Koop-Partien.
// ---------------------------------------------------------------------------
const COOP_BODY = 768 * 1024;
const COOP_IDLE_MS = 2 * 60 * 60 * 1000;
const COOP_EMPTY_MS = 10 * 60 * 1000; // eröffnet, aber nie ein Stand gekommen (die App schickt ihn sofort)
const MAX_COOPS = 200;
// Alle Koop- und PvP-Stände zusammen. Echte Stände sind wenige KB groß und passen immer; ist das Budget
// erschöpft, werden nur ungewöhnlich große neue Stände abgelehnt.
const STATE_BUDGET = 64 * 1024 * 1024;
const STATE_SMALL = 64 * 1024;
const COOP_GUESTS = 3;
const CMD_RE = /^[a-z]{2,12}(:[-0-9A-Za-z_.,]{0,60})?$/;
let coops = new Map();

function coopCode() {
  for (let i = 0; i < 50; i++) {
    const c = newCode();
    if (c && !coops.has(c)) return c;
  }
  return null;
}

function storedState() {
  let sum = 0;
  for (const co of coops.values()) sum += co.state?.length || 0;
  for (const m of pvps.values()) for (const p of m.players) sum += p.state?.length || 0;
  return sum;
}

function coopCreate(body, addr) {
  coopSweep();
  if (coops.size >= MAX_COOPS) return [503, { error: 'server_full' }];
  const denied = mayCreate(addr, coops, 'coop');
  if (denied) return denied;
  const name = cleanName(body.name, 'Gastgeber');
  const c = coopCode();
  if (!c) return [503, { error: 'full' }];
  const co = { code: c, host: { name, token: token() }, guests: [], state: null, version: 0, cmds: [], nextCmd: 1, touched: Date.now(), closed: false };
  coops.set(c, co);
  origin.set(co, addr);
  remember(co, addr);
  return [200, { code: c, token: co.host.token }];
}

function coopJoin(co, body) {
  if (co.closed) return [409, { error: 'closed' }];
  if (co.guests.length >= COOP_GUESTS) return [409, { error: 'full' }];
  const g = { name: cleanName(body.name, `Wächter ${co.guests.length + 1}`), token: token() };
  co.guests.push(g);
  return [200, { token: g.token, host: co.host.name }];
}

function coopState(co, body) {
  if (body.token !== co.host.token) return [403, { error: 'not_host' }];
  if (typeof body.state === 'string' && body.state.length > 0 && !co.closed) {
    if (body.state.length > STATE_SMALL && storedState() - (co.state?.length || 0) + body.state.length > STATE_BUDGET) return [503, { error: 'server_full' }];
    co.state = body.state; co.version++;
  }
  const after = Number(body.after) || 0;
  co.cmds = co.cmds.filter((c) => c.id > after);
  return [200, { version: co.version, cmds: co.cmds, guests: co.guests.map((g) => g.name) }];
}

function coopCmd(co, body) {
  const g = co.guests.find((x) => x.token === body.token);
  if (!g) return [403, { error: 'not_guest' }];
  if (co.closed) return [409, { error: 'closed' }];
  const cmd = String(body.cmd || '');
  if (!CMD_RE.test(cmd)) return [400, { error: 'bad_cmd' }];
  if (co.cmds.length >= 300) return [429, { error: 'busy' }];
  const entry = { id: co.nextCmd++, by: g.name, cmd };
  co.cmds.push(entry);
  return [200, { id: entry.id }];
}

function coopClose(co, body) {
  if (body.token === co.host.token) { co.closed = true; co.state = null; } // den Stand braucht niemand mehr
  else co.guests = co.guests.filter((g) => g.token !== body.token);
  return [200, { ok: true }];
}

function coopView(co, since) {
  const v = Number(since) || 0;
  return { code: co.code, host: co.host.name, guests: co.guests.map((g) => g.name), version: co.version, closed: co.closed, state: co.version > v ? co.state : null };
}

function coopSweep() {
  const now = Date.now();
  for (const [c, co] of coops) if (now - co.touched > (co.version ? COOP_IDLE_MS : COOP_EMPTY_MS)) coops.delete(c);
}

const COOP_ROUTES = new Map(Object.entries({ join: coopJoin, state: coopState, cmd: coopCmd, close: coopClose }));

async function coopRoute(req, res, parts, url, addr) {
  if (parts.length === 1 && req.method === 'POST') { const [s, o] = coopCreate(await readBody(req), addr); return send(res, s, o); }
  const [co, missing] = find(coops, parts[1], addr);
  if (!co) return send(res, ...missing);
  if (parts.length === 2 && req.method === 'GET') return send(res, 200, coopView(co, url.searchParams.get('since')));
  if (parts.length === 3 && req.method === 'POST') {
    const handler = COOP_ROUTES.get(parts[2]);
    if (!handler) return send(res, 404, { error: 'not_found' });
    const [s, o] = handler(co, await readBody(req, parts[2] === 'state' ? COOP_BODY : MAX_BODY));
    if (s === 200) co.touched = Date.now();
    return send(res, s, o);
  }
  return send(res, 405, { error: 'method' });
}

// ---------------------------------------------------------------------------
// Multiplayer PvP: Jeder Spieler spielt sein eigenes Gebiet (zunächst wie das normale Spiel) auf
// einer gemeinsamen Karte mit Neutren dazwischen. Jeder lädt regelmäßig sein gepacktes Gebiet hoch
// und holt die der anderen. Nur im Speicher.
// ---------------------------------------------------------------------------
const PVP_MAX_PLAYERS = 4;
const PVP_BODY = 64 * 1024;
const PVP_STATE = 32 * 1024;
const PVP_LENGTHS = ['short', 'normal', 'long', 'epic'];
const MAX_PVPS = 200;
// Taten gegen Mitspieler: vier auf Vorrat, danach eine je 10 s. Im Spiel kosten sie Gold oder kommen alle paar Tage.
// Überzählige gehen nicht verloren, die App schickt ihre letzten 20 bei jedem Abgleich erneut mit.
const ACT_PACE = { burst: 4, perSec: 1 / 10 };
const ACT_KEEP = 20;
let pvps = new Map();
let pvpVersion = 0;

function pvpCreate(body, addr) {
  pvpSweep();
  if (pvps.size >= MAX_PVPS) return [503, { error: 'server_full' }];
  const denied = mayCreate(addr, pvps, 'pvp');
  if (denied) return denied;
  let c = null;
  for (let i = 0; i < 50 && !c; i++) { const n = newCode(); if (n && !pvps.has(n) && !coops.has(n)) c = n; }
  if (!c) return [503, { error: 'full' }];
  const host = { name: cleanName(body.name, 'Spieler 1'), token: token(), seat: 0, state: null, version: 0, left: false, info: null };
  const m = { code: c, players: [host], started: false, seed: 0, closed: false, touched: Date.now(), ai: 0, length: pvpLength(body.length), result: null };
  pvps.set(c, m);
  origin.set(m, addr);
  remember(m, addr);
  return [200, { code: c, token: host.token, seat: 0 }];
}

/** Spiellänge eines Raums; Unbekanntes wird „normal“. */
function pvpLength(v) { return PVP_LENGTHS.includes(v) ? v : 'normal'; }
const pvpAiCount = (m) => m.ai || 0;
const pvpSeats = (m) => m.players.length + pvpAiCount(m);

/** Gastgeber legt im Warteraum die Zahl der KI-Sitze fest (0–3, zusammen mit Menschen höchstens 4). */
function pvpAi(m, body) {
  if (body.token !== m.players[0].token) return [403, { error: 'not_host' }];
  if (m.closed) return [409, { error: 'closed' }];
  if (m.started) return [409, { error: 'started' }];
  const ai = Number(body.ai);
  if (!Number.isInteger(ai) || ai < 0 || ai > PVP_MAX_PLAYERS - 1) return [400, { error: 'ai' }];
  if (m.players.length + ai > PVP_MAX_PLAYERS) return [409, { error: 'full' }];
  m.ai = ai;
  return [200, pvpView(m, 0)];
}

function pvpBegin(m) {
  m.started = true;
  m.seed = crypto.randomInt(1, 2 ** 31 - 1);
}

/**
 * Ergebnis einer PvP-Partie: Sitze vom Sieger abwärts, KI-Sitze eingeschlossen. Die erste gültige
 * Meldung zählt; KI-Sitze gehen als ein Spieler „KI“ in die Elo ein (wie beim Krieg der Dörfer).
 */
function pvpResult(m, body) {
  if (!m.players.some((p) => p.token === body.token)) return [403, { error: 'not_player' }];
  if (!m.started) return [409, { error: 'not_started' }];
  if (m.result) return [200, { already: true, leaderboard: top(20) }];
  const n = pvpSeats(m);
  const order = Array.isArray(body.order) ? body.order.map(Number) : [];
  if (order.length !== n || new Set(order).size !== n || order.some((x) => !Number.isInteger(x) || x < 0 || x >= n)) {
    return [400, { error: 'order' }];
  }
  m.result = { order, at: Date.now() };
  rate(order.map((s) => (s < m.players.length ? m.players[s].name : AI_NAME)));
  save();
  return [200, { leaderboard: top(20) }];
}

function pvpJoin(m, body) {
  if (m.closed) return [409, { error: 'closed' }];
  if (m.started) return [409, { error: 'started' }];
  if (pvpSeats(m) >= PVP_MAX_PLAYERS) return [409, { error: 'full' }];
  const p = { name: cleanName(body.name, `Spieler ${m.players.length + 1}`), token: token(), seat: m.players.length, state: null, version: 0, left: false, info: null };
  m.players.push(p);
  return [200, { token: p.token, seat: p.seat, host: m.players[0].name }];
}

function pvpStart(m, body) {
  if (body.token !== m.players[0].token) return [403, { error: 'not_host' }];
  if (m.closed) return [409, { error: 'closed' }];
  if (m.started) return [409, { error: 'started' }];
  if (pvpSeats(m) < 2) return [409, { error: 'alone' }];
  pvpBegin(m);
  return [200, pvpView(m, 0)];
}

/** Nimmt neue Taten nur mit steigender Nummer und in Maßen an; weitergereicht wird, was angenommen ist. */
function acceptActs(p, sent) {
  if (!p.acts) { p.acts = []; p.lastAct = 0; p.actPace = bucket(ACT_PACE); }
  for (const a of [...sent].sort((x, y) => x.id - y.id)) {
    if (a.id <= p.lastAct) continue;
    if (!take(p.actPace, ACT_PACE)) break;
    p.lastAct = a.id;
    p.acts.push(a);
  }
  p.acts.splice(0, Math.max(0, p.acts.length - ACT_KEEP));
  const ids = new Set(sent.map((a) => a.id));
  return p.acts.filter((a) => ids.has(a.id));
}

function pvpState(m, body) {
  const p = m.players.find((x) => x.token === body.token);
  if (!p) return [403, { error: 'not_player' }];
  if (!m.started) return [409, { error: 'not_started' }];
  if (typeof body.state === 'string' && body.state.length > 0) {
    if (body.state.length > PVP_STATE) return [413, { error: 'too_big' }]; // bleibt unter STATE_SMALL, MAX_PVPS deckelt die Summe
    p.state = body.state; p.version = ++pvpVersion;
  }
  if (body.info && typeof body.info === 'object') {
    const n = (v) => Math.max(0, Math.min(1e6, Math.floor(Number(v) || 0)));
    const i = body.info;
    const str = (v, max) => String(v ?? '').replace(/[\u0000-\u001f]/g, '').slice(0, max);
    const mercs = Array.isArray(i.mercs) ? i.mercs.slice(0, 12).map((m) => str(m, 40)).filter((m) => m.length > 0) : [];
    // Wer dieses Dorf eingenommen hat und welches es eingenommen hat (-1: keins)
    const seatOf = (v) => (Number.isInteger(v) && v >= 0 && v < PVP_MAX_PLAYERS ? v : -1);
    const kinds = new Set(['poach', 'raid', 'invade', 'invres', 'tribute']);
    const acts = Array.isArray(i.acts) ? i.acts.slice(-20).filter((a) => a && kinds.has(a.kind)).map((a) => ({
      id: n(a.id), to: Math.min(PVP_MAX_PLAYERS - 1, n(a.to)), kind: a.kind, name: str(a.name, a.kind === 'invade' ? 500 : 40), building: !!a.building, kills: Math.min(a.kind === 'tribute' ? 500 : a.kind === 'invres' ? 9 : 5, n(a.kills)),
    })) : [];
    // Der gemeinsame Kult im Neutrum: Fassung, Zustand, Herrscher, Spielstil, Gründer, angerichteter Schaden
    const npcStates = new Set(['DEFEATED', 'ANNEXED', 'PUPPET', 'RUINS', 'YOURS', 'VACANT', 'NEUTRAL']);
    const word = (v) => str(v, 20).replace(/[^A-Z_]/g, '');
    const cult = (c) => {
      const o = { d: n(c.d) };
      if (n(c.v) > 0 && npcStates.has(c.st)) {
        o.v = n(c.v); o.st = c.st;
        if (c.o !== undefined) o.o = Math.min(PVP_MAX_PLAYERS - 1, n(c.o));
        if (c.r) o.r = str(c.r, 40);
        if (c.y) o.y = word(c.y);
        if (c.f) o.f = word(c.f);
      }
      return o;
    };
    const npc = i.npc && typeof i.npc === 'object' ? cult(i.npc) : null;
    // Weitere Kulte (je Neutrum einer) mit ihrer Nummer; der erste steht unter „npc“
    const npcs = Array.isArray(i.npcs) ? i.npcs.slice(0, 5).filter((c) => c && typeof c === 'object' && n(c.k) >= 1 && n(c.k) <= 5).map((c) => ({ k: n(c.k), ...cult(c) })) : [];
    p.info = {
      day: n(i.day), wave: n(i.wave), heart: n(i.heart), renown: n(i.renown), over: !!i.over,
      ally: Array.isArray(i.ally) ? [...new Set(i.ally.slice(0, PVP_MAX_PLAYERS).map(seatOf))].filter((s) => s >= 0) : [],
      fallenTo: seatOf(i.fallenTo), conquered: seatOf(i.conquered),
      pop: n(i.pop), guild: Math.min(3, n(i.guild)), rep: Math.min(100, n(i.rep)), mercs, acts: acceptActs(p, acts), npc, npcs,
    };
  }
  return [200, pvpView(m, Number(body.since) || 0)];
}

function pvpClose(m, body) {
  const p = m.players.find((x) => x.token === body.token);
  if (!p) return [403, { error: 'not_player' }];
  if (p.seat === 0) m.closed = true;
  else if (!m.started) { m.players = m.players.filter((x) => x !== p); m.players.forEach((x, i) => { x.seat = i; }); }
  else p.left = true;
  return [200, { ok: true }];
}

function pvpView(m, since) {
  return {
    code: m.code, started: m.started, seed: m.seed, closed: m.closed, version: pvpVersion,
    length: m.length || 'normal', ai: pvpAiCount(m), seats: pvpSeats(m),
    aiSeats: Array.from({ length: pvpAiCount(m) }, (_, i) => m.players.length + i),
    finished: !!m.result,
    players: m.players.map((p) => ({ name: p.name, seat: p.seat, left: p.left, info: p.info })),
    states: m.players.filter((p) => p.state && p.version > since).map((p) => ({ seat: p.seat, state: p.state })),
  };
}

function pvpSweep() {
  const now = Date.now();
  for (const [c, m] of pvps) if (now - m.touched > COOP_IDLE_MS) pvps.delete(c);
}

const PVP_ROUTES = new Map(Object.entries({ join: pvpJoin, start: pvpStart, state: pvpState, close: pvpClose, ai: pvpAi, result: pvpResult }));

async function pvpRoute(req, res, parts, url, addr) {
  if (parts.length === 1 && req.method === 'POST') { const [s, o] = pvpCreate(await readBody(req), addr); return send(res, s, o); }
  const [m, missing] = find(pvps, parts[1], addr);
  if (!m) return send(res, ...missing);
  if (parts.length === 2 && req.method === 'GET') {
    const v = pvpView(m, Number(url.searchParams.get('since')) || 0);
    // Neuere Apps schicken das Token im Kopf „X-Token“, damit es nicht in Adressen und Protokollen steht.
    const tok = req.headers['x-token'] || url.searchParams.get('token');
    const me = m.players.find((p) => p.token === tok);
    if (me) v.you = me.seat;
    return send(res, 200, v);
  }
  if (parts.length === 3 && req.method === 'POST') {
    const handler = PVP_ROUTES.get(parts[2]);
    if (!handler) return send(res, 404, { error: 'not_found' });
    const [s, o] = handler(m, await readBody(req, parts[2] === 'state' ? PVP_BODY : MAX_BODY));
    if (s === 200) m.touched = Date.now();
    return send(res, s, o);
  }
  return send(res, 405, { error: 'method' });
}

// ---------------------------------------------------------------------------
// Spielersuche (Matchmaking) für PvP: Tickets mit derselben Spiellänge und nahem Elo-Wert
// (gemeinsame Rangliste mit dem Krieg der Dörfer) kommen in einen Raum, der gleich gestartet ist.
// Das Suchfenster beginnt bei ±100 und wächst alle 5 s um 50. Wer 30 s gewartet hat, spielt mit
// den passenden Wartenden, die es gibt; freie Sitze übernimmt die KI. Gesucht wird bei jeder
// Anfrage, ein Zeitgeber ist nicht nötig. Nur im Speicher.
// ---------------------------------------------------------------------------
const MATCH = {
  windowStart: 100,
  windowStep: 50,
  stepMs: 5000,
  aiAfterMs: Number(process.env.MATCH_AI_AFTER_MS) || 30 * 1000,
  expireMs: 60 * 1000, // so lange ohne Nachfrage → Ticket verfällt
  maxTickets: 1000,
};
let tickets = new Map(); // id → { id, name, length, size, rating, created, polled, match }
let clock = () => Date.now();

const matchWindow = (t, now) => MATCH.windowStart + MATCH.windowStep * Math.floor(Math.max(0, now - t.created) / MATCH.stepMs);
const fits = (a, b, now) => a.length === b.length && a.name !== b.name
  && Math.abs(a.rating - b.rating) <= Math.min(matchWindow(a, now), matchWindow(b, now));
const waiting = () => [...tickets.values()].filter((t) => !t.match);

function matchRoom(group, ai) {
  if (pvps.size >= MAX_PVPS) return false; // Server voll: weiter warten
  let c = null;
  for (let i = 0; i < 50 && !c; i++) { const n = newCode(); if (n && !pvps.has(n) && !coops.has(n)) c = n; }
  if (!c) return false;
  const players = group.map((t, i) => ({ name: t.name, token: token(), seat: i, state: null, version: 0, left: false, info: null }));
  const m = { code: c, players, started: false, seed: 0, closed: false, touched: Date.now(), ai, length: group[0].length, result: null };
  pvpBegin(m);
  pvps.set(c, m);
  origin.set(m, group[0].addr);
  for (const t of group) remember(m, t.addr);
  group.forEach((t, i) => { t.match = { code: c, token: players[i].token, seat: i, players: players.map((p) => p.name), ai }; });
  return true;
}

function matchSweep() {
  const now = clock();
  for (const [id, t] of tickets) if (now - t.polled > MATCH.expireMs) tickets.delete(id);
  const queue = waiting().sort((a, b) => a.created - b.created);
  for (const anchor of queue) {
    if (anchor.match) continue;
    const group = [anchor];
    let size = anchor.size;
    for (const c of queue) {
      if (c.match || group.includes(c) || group.length >= size) continue;
      if (!group.every((g) => fits(g, c, now))) continue;
      if (group.length + 1 > c.size) continue;
      group.push(c);
      size = Math.min(size, c.size);
    }
    if (group.length >= size) matchRoom(group, 0);
    else if (now - anchor.created >= MATCH.aiAfterMs) matchRoom(group, size - group.length);
  }
}

function matchQueue(body, addr) {
  matchSweep();
  const size = body.size === undefined ? 2 : Number(body.size);
  if (!Number.isInteger(size) || size < 2 || size > PVP_MAX_PLAYERS) return [400, { error: 'size' }];
  if (body.length !== undefined && !PVP_LENGTHS.includes(body.length)) return [400, { error: 'length' }];
  const name = cleanName(body.name, 'Spieler');
  // Wer erneut sucht, ersetzt sein altes Ticket (die Elo hängt am Namen).
  for (const t of waiting()) if (t.name === name) tickets.delete(t.id);
  if (tickets.size >= MATCH.maxTickets) return [503, { error: 'full' }];
  // Aus jeder Suche kann eine Partie werden (notfalls mit KI), also gelten dieselben Grenzen wie beim Eröffnen.
  const denied = mayCreate(addr, pvps, 'pvp');
  if (denied) return denied;
  const now = clock();
  const t = { id: token(), addr, name, length: pvpLength(body.length), size, rating: board.get(name)?.rating ?? 1000, created: now, polled: now, match: null };
  tickets.set(t.id, t);
  matchSweep();
  return [200, { ticket: t.id }];
}

function matchPoll(t) {
  t.polled = clock();
  matchSweep();
  if (t.match) return [200, { status: 'matched', ...t.match }];
  const now = clock();
  return [200, {
    status: 'waiting',
    waited: Math.floor((now - t.created) / 1000),
    window: matchWindow(t, now),
    queue: waiting().filter((x) => x.length === t.length).length,
  }];
}

function matchCancel(t) {
  if (t.match) return [409, { error: 'matched', status: 'matched', ...t.match }];
  tickets.delete(t.id);
  return [200, { ok: true }];
}

async function matchRoute(req, res, parts, addr) {
  if (parts.length === 1 && req.method === 'POST') { const [s, o] = matchQueue(await readBody(req), addr); return send(res, s, o); }
  matchSweep();
  const t = tickets.get(String(parts[1] || ''));
  if (!t) return send(res, 404, { error: 'no_ticket' });
  if (parts.length === 2 && req.method === 'GET') { const [s, o] = matchPoll(t); return send(res, s, o); }
  if (parts.length === 3 && parts[2] === 'cancel' && req.method === 'POST') { const [s, o] = matchCancel(t); return send(res, s, o); }
  return send(res, 405, { error: 'method' });
}

// ---------------------------------------------------------------------------
// Feedback-Box: Die App schickt Ideen, Fehler und Lob, der Server reicht sie an Discord weiter.
// Was noch nicht zugestellt ist, liegt in data/feedback.json und wird erneut versucht.
// ---------------------------------------------------------------------------
const FEEDBACK_KINDS = { idea: ['💡 Idee', 0xe8b04a], bug: ['🐞 Fehler', 0xc0392b], balance: ['⚖️ Balance', 0x8a63d2], praise: ['❤️ Lob', 0x5fa85a] };
const FEEDBACK_TEXT = 1500;
const FEEDBACK_PENDING = 500;
const FEEDBACK_WINDOW_MS = 10 * 60 * 1000;
const FEEDBACK_PER_IP = 10;
const FEEDBACK_RETRY_MS = 30 * 1000;
let feedbackPending = [];
let feedbackSeen = new Set(); // Kennungen, damit ein wiederholtes Senden nicht doppelt ankommt
let feedbackHits = new Map(); // IP → Zeitpunkte
let feedbackBusy = false;
let feedbackTimer = null;

function feedbackLoad() {
  try { feedbackPending = JSON.parse(fs.readFileSync(path.join(DATA_DIR, 'feedback.json'), 'utf8')) || []; } catch { feedbackPending = []; }
  feedbackSeen = new Set(feedbackPending.map((f) => f.id));
}

function feedbackSave() {
  fs.mkdirSync(DATA_DIR, { recursive: true });
  writeAtomic('feedback.json', JSON.stringify(feedbackPending));
}

function feedbackAdd(body, ip) {
  // Zeilenumbrüche bleiben erhalten, andere Steuerzeichen fallen weg.
  const text = String(body.text ?? '').replace(/\r\n?/g, '\n').replace(/[\u0000-\u0009\u000b-\u001f\u007f]/g, ' ').trim().slice(0, FEEDBACK_TEXT);
  if (text.length < 3) return [400, { error: 'empty' }];
  if (!Object.hasOwn(FEEDBACK_KINDS, body.kind)) return [400, { error: 'bad_kind' }];
  const id = clean(body.id, 40) || token();
  if (feedbackSeen.has(id)) return [200, { ok: true }];
  const now = Date.now();
  const hits = (feedbackHits.get(ip) || []).filter((t) => now - t < FEEDBACK_WINDOW_MS);
  if (hits.length >= FEEDBACK_PER_IP) return [429, { error: 'busy' }];
  if (feedbackPending.length >= FEEDBACK_PENDING) return [503, { error: 'full' }];
  feedbackPending.push({ id, kind: body.kind, text, name: clean(body.name, 20), info: clean(body.info, 200), at: now });
  // Erst sichern, dann zusagen: Schlägt das Speichern fehl, behält die App den Eintrag.
  try { feedbackSave(); } catch (e) {
    feedbackPending.pop();
    console.error('feedback save failed:', e.message);
    return [503, { error: 'save' }];
  }
  hits.push(now);
  feedbackHits.set(ip, hits);
  feedbackSeen.add(id);
  if (feedbackSeen.size > 2000) feedbackSeen.delete(feedbackSeen.values().next().value);
  feedbackDeliver();
  return [200, { ok: true }];
}

function feedbackMessage(f) {
  const [title, color] = FEEDBACK_KINDS[f.kind];
  return {
    username: 'Velthar Feedback',
    allowed_mentions: { parse: [] }, // niemand kann über das Feedback @everyone auslösen
    embeds: [{
      title, color, description: f.text, timestamp: new Date(f.at).toISOString(),
      author: { name: f.name || 'Anonym' },
      ...(f.info ? { footer: { text: f.info } } : {}),
    }],
  };
}

/** Schickt Wartendes der Reihe nach an Discord; bei Fehlern später noch einmal. */
async function feedbackDeliver() {
  if (feedbackBusy || feedbackTimer || !FEEDBACK_WEBHOOK) return;
  feedbackBusy = true;
  let wait = 0;
  try {
    while (feedbackPending.length && !wait) {
      const f = feedbackPending[0];
      const res = await fetch(FEEDBACK_WEBHOOK, {
        method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(feedbackMessage(f)), signal: AbortSignal.timeout(10000),
      });
      await res.arrayBuffer();
      if (res.ok || res.status === 400) {
        // 400: Discord nimmt genau diesen Eintrag nie an – er darf die anderen nicht aufhalten.
        if (!res.ok) console.error('feedback rejected by Discord:', JSON.stringify(f));
        feedbackPending = feedbackPending.filter((x) => x !== f);
        feedbackSave();
      } else {
        console.error('feedback delivery failed: HTTP', res.status);
        wait = Math.max(FEEDBACK_RETRY_MS, (Number(res.headers.get('retry-after')) || 0) * 1000);
      }
    }
  } catch (e) {
    console.error('feedback delivery failed:', e.name);
    wait = FEEDBACK_RETRY_MS;
  }
  feedbackBusy = false;
  if (wait) {
    feedbackTimer = setTimeout(() => { feedbackTimer = null; feedbackDeliver(); }, wait);
    feedbackTimer.unref?.();
  }
}

function feedbackSweep() {
  const now = Date.now();
  for (const [ip, hits] of feedbackHits) if (hits.every((t) => now - t >= FEEDBACK_WINDOW_MS)) feedbackHits.delete(ip);
}

async function feedbackRoute(req, res, parts, addr) {
  if (parts.length !== 1 || req.method !== 'POST') return send(res, 405, { error: 'method' });
  const [s, o] = feedbackAdd(await readBody(req), addr);
  return send(res, s, o);
}

/** Nur für Tests: Speicher leeren und neu laden. */
function reset() {
  rooms = new Map(); board = new Map(); coops = new Map(); pvps = new Map(); clients = new Map();
  origin = new WeakMap(); known = new WeakMap(); pace = new WeakMap(); foreignRun = new WeakMap(); seen = new WeakMap(); tickets = new Map();
  feedbackPending = []; feedbackSeen = new Set(); feedbackHits = new Map(); clearTimeout(feedbackTimer); feedbackTimer = null;
}
/** Nur für Tests: Uhr der Spielersuche ersetzen (null → echte Zeit). */
function setNow(fn) { clock = fn || (() => Date.now()); }
/** Zeiten der Spielersuche anpassen, z. B. { aiAfterMs: 1000 }. */
function setMatchTiming(o) { Object.assign(MATCH, o || {}); }

if (require.main === module) {
  load();
  feedbackLoad();
  feedbackDeliver();
  setInterval(() => { sweep(); coopSweep(); pvpSweep(); sweepClients(); matchSweep(); feedbackSweep(); }, 60 * 1000).unref();
  // Ein einzelner Fehler darf nicht alle laufenden Partien beenden: festhalten und weiter dienen.
  process.on('unhandledRejection', (e) => console.error('unhandled rejection:', e));
  process.on('uncaughtException', (e) => console.error('uncaught exception:', e));
  for (const sig of ['SIGINT', 'SIGTERM']) process.on(sig, () => { flush(); process.exit(0); });
  // Belegter Port: beenden, damit der Hoster es merkt, statt ohne Ohr weiterzulaufen.
  server.on('error', (e) => { console.error('server error:', e.message); if (!server.listening) process.exit(1); });
  server.listen(PORT, '0.0.0.0', () => {
    console.log(`Velthar room server on port ${PORT} (${rooms.size} rooms loaded)`);
    // Pelican/Pterodactyl erkennen den Start an einer dieser Zeilen.
    console.log('Server started. Listening and online.');
  });
}

module.exports = {
  server, load, flush, reset, sweep, addressOf, setNow, setMatchTiming, MATCH,
  feedbackLoad, get feedbackPending() { return feedbackPending; },
  get rooms() { return rooms; }, get board() { return board; }, get pvps() { return pvps; }, get coops() { return coops; }, get clients() { return clients; },
  get tickets() { return tickets; },
};
