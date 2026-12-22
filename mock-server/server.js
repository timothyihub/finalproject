// Mock warehouse picking API for the Android final project.
// Zero dependencies: node:http + node:sqlite. Run with `npm start` (Node 22.13+ / 24).

const http = require('node:http');
const crypto = require('node:crypto');
const os = require('node:os');
const store = require('./db');

const PORT = Number(process.env.PORT || 3000);
const HOST = process.env.HOST || '0.0.0.0';
const TOKEN_TTL_SECONDS = Number(process.env.TOKEN_TTL_SECONDS || 3600);

const db = store.open();

// ---------------------------------------------------------------------------
// Failure simulation (Day 12). Changed through /__mock/chaos, applies to /api/* only.
// ---------------------------------------------------------------------------
const CHAOS_DEFAULTS = {
  delayMs: 0,          // extra latency added before every /api response
  fail: null,          // '401' | '403' | '409' | '500' | '503' | 'timeout' | 'drop'
  failTimes: 0,        // how many upcoming /api requests get `fail` (-1 = until cleared)
  pickAfterCommit: null, // 'timeout' | 'drop': save the pick, then never deliver the response
  pickAfterCommitTimes: 0,
};
let chaos = { ...CHAOS_DEFAULTS };
const HANG_MS = 60_000; // longer than OkHttp's default 10 s read timeout

// ---------------------------------------------------------------------------
// Helpers
// ---------------------------------------------------------------------------
class ApiError extends Error {
  constructor(status, code, message, details) {
    super(message);
    this.status = status;
    this.code = code;
    this.details = details;
  }
}

function send(res, status, body, headers = {}) {
  if (res.writableEnded || res.destroyed) return;
  const payload = body === undefined ? '' : JSON.stringify(body);
  res.writeHead(status, {
    ...(body === undefined ? {} : { 'Content-Type': 'application/json; charset=utf-8' }),
    'Content-Length': Buffer.byteLength(payload),
    ...headers,
  });
  res.end(payload);
}

function sendError(res, err) {
  const body = { error: err.code, message: err.message };
  if (err.details) body.details = err.details;
  const headers = err.status === 401 ? { 'WWW-Authenticate': 'Bearer' } : {};
  send(res, err.status, body, headers);
}

const MAX_BODY_BYTES = 64 * 1024;

function readJson(req) {
  return new Promise((resolve, reject) => {
    let size = 0;
    const chunks = [];
    req.on('data', (c) => {
      size += c.length;
      if (size > MAX_BODY_BYTES) {
        reject(new ApiError(413, 'payload_too_large', 'Request body is too large'));
        req.destroy();
      } else chunks.push(c);
    });
    req.on('end', () => {
      const raw = Buffer.concat(chunks).toString('utf8');
      if (!raw.trim()) return resolve({});
      try {
        const parsed = JSON.parse(raw);
        if (parsed === null || typeof parsed !== 'object' || Array.isArray(parsed)) {
          return reject(new ApiError(400, 'invalid_json', 'Request body must be a JSON object'));
        }
        resolve(parsed);
      } catch {
        reject(new ApiError(400, 'invalid_json', 'Request body is not valid JSON'));
      }
    });
    req.on('error', reject);
  });
}

const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

function hang(res) {
  // Never answer: the client hits its read timeout. Close the socket later to free it.
  setTimeout(() => res.destroy(), HANG_MS).unref();
}

// ---------------------------------------------------------------------------
// Data access
// ---------------------------------------------------------------------------
const q = {
  userByName: db.prepare('SELECT * FROM users WHERE username = ?'),
  insertSession: db.prepare('INSERT INTO sessions (token, user_id, expires_at) VALUES (?, ?, ?)'),
  sessionByToken: db.prepare(`SELECT s.token, s.expires_at, u.id AS user_id, u.username, u.role
                              FROM sessions s JOIN users u ON u.id = s.user_id WHERE s.token = ?`),
  deleteSession: db.prepare('DELETE FROM sessions WHERE token = ?'),
  deleteExpiredSessions: db.prepare('DELETE FROM sessions WHERE expires_at <= ?'),
  expireAllSessions: db.prepare('UPDATE sessions SET expires_at = ?'),
  allOrders: db.prepare('SELECT * FROM orders ORDER BY creation_date DESC, id'),
  ordersByStatus: db.prepare('SELECT * FROM orders WHERE status = ? ORDER BY creation_date DESC, id'),
  orderById: db.prepare('SELECT * FROM orders WHERE id = ?'),
  allLines: db.prepare('SELECT * FROM order_lines ORDER BY order_id, position'),
  linesByOrder: db.prepare('SELECT * FROM order_lines WHERE order_id = ? ORDER BY position'),
  lineInOrder: db.prepare('SELECT * FROM order_lines WHERE id = ? AND order_id = ?'),
  addPicked: db.prepare('UPDATE order_lines SET picked_quantity = picked_quantity + ? WHERE id = ?'),
  setStatus: db.prepare('UPDATE orders SET status = ? WHERE id = ?'),
  pickByRequestId: db.prepare('SELECT * FROM picks WHERE request_id = ?'),
  insertPick: db.prepare(`INSERT INTO picks (request_id, order_id, order_line_id, picked_quantity, user_id, created_at)
                          VALUES (?, ?, ?, ?, ?, ?)`),
  resetPicked: db.prepare('UPDATE order_lines SET picked_quantity = 0 WHERE id = ?'),
  activityByRequestId: db.prepare('SELECT * FROM order_activity_log WHERE request_id = ?'),
  insertActivity: db.prepare(`INSERT INTO order_activity_log
    (request_id, action, order_id, order_line_id, user_id, quantity, picked_before, picked_after, created_at)
    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)`),
};

// Activity rows joined with the user and line they refer to, newest first.
const ACTIVITY_SELECT = `
  SELECT a.*, u.username, l.item_name
  FROM order_activity_log a
  JOIN users u ON u.id = a.user_id
  JOIN order_lines l ON l.id = a.order_line_id`;
const ACTIVITY_ORDER = 'ORDER BY a.created_at DESC, a.id DESC';

// JSON shape mirrors the Kotlin Order / OrderLine models; dates are epoch millis.
function lineDto(row) {
  return {
    id: row.id,
    itemName: row.item_name,
    location: row.location,
    requiredQuantity: row.required_quantity,
    pickedQuantity: row.picked_quantity,
    price: row.price,
  };
}

function orderDto(row, lines) {
  return {
    id: row.id,
    status: row.status,
    creationDate: row.creation_date,
    deliveryDate: row.delivery_date,
    lines: lines.map(lineDto),
  };
}

function activityDto(row) {
  return {
    id: row.id,
    action: row.action,
    orderId: row.order_id,
    orderLineId: row.order_line_id,
    itemName: row.item_name,
    quantity: row.quantity,
    pickedBefore: row.picked_before,
    pickedAfter: row.picked_after,
    username: row.username,
    createdAt: row.created_at,
  };
}

function loadOrder(orderId) {
  const row = q.orderById.get(orderId);
  return row ? orderDto(row, q.linesByOrder.all(orderId)) : null;
}

function statusFor(lines) {
  if (lines.every((l) => l.picked_quantity >= l.required_quantity)) return 'COMPLETED';
  if (lines.some((l) => l.picked_quantity > 0)) return 'PICKING';
  return 'PENDING';
}

// ---------------------------------------------------------------------------
// Auth
// ---------------------------------------------------------------------------
function authenticate(req) {
  const header = req.headers.authorization || '';
  const match = /^Bearer\s+(\S+)$/i.exec(header);
  if (!match) throw new ApiError(401, 'missing_token', 'Missing bearer token. Log in first.');
  const session = q.sessionByToken.get(match[1]);
  if (!session) throw new ApiError(401, 'invalid_token', 'Invalid session. Please log in again.');
  if (session.expires_at <= Date.now()) {
    q.deleteSession.run(session.token);
    throw new ApiError(401, 'token_expired', 'Your session has expired. Please log in again.');
  }
  return session;
}

async function login(req, res) {
  const body = await readJson(req);
  // LoginRequestDto sends `username`; `email` is accepted too since the UI field is an email.
  const username = typeof body.username === 'string' ? body.username : body.email;
  const { password } = body;
  if (typeof username !== 'string' || !username.trim() || typeof password !== 'string' || !password) {
    throw new ApiError(400, 'validation_error', 'Username and password are required');
  }
  const user = q.userByName.get(username.trim().toLowerCase());
  if (!user || !store.verifyPassword(password, user.password_hash)) {
    throw new ApiError(401, 'invalid_credentials', 'Invalid email or password');
  }
  q.deleteExpiredSessions.run(Date.now());
  const token = crypto.randomBytes(24).toString('base64url');
  q.insertSession.run(token, user.id, Date.now() + TOKEN_TTL_SECONDS * 1000);
  // Exactly the fields of LoginResponseDto, so a default (strict) kotlinx Json can parse it.
  send(res, 200, { access_token: token, token_type: 'Bearer' });
}

function logout(req, res) {
  const session = authenticate(req);
  q.deleteSession.run(session.token);
  send(res, 204);
}

// ---------------------------------------------------------------------------
// Orders
// ---------------------------------------------------------------------------
const STATUSES = ['PENDING', 'PICKING', 'COMPLETED'];

function listOrders(req, res, url) {
  authenticate(req);
  const status = url.searchParams.get('status');
  let rows;
  if (status) {
    const s = status.toUpperCase();
    if (!STATUSES.includes(s)) {
      throw new ApiError(400, 'validation_error', `status must be one of ${STATUSES.join(', ')}`);
    }
    rows = q.ordersByStatus.all(s);
  } else {
    rows = q.allOrders.all();
  }
  const linesByOrder = new Map();
  for (const l of q.allLines.all()) {
    if (!linesByOrder.has(l.order_id)) linesByOrder.set(l.order_id, []);
    linesByOrder.get(l.order_id).push(l);
  }
  send(res, 200, rows.map((r) => orderDto(r, linesByOrder.get(r.id) || [])));
}

function getOrder(req, res, orderId) {
  authenticate(req);
  const order = loadOrder(orderId);
  if (!order) throw new ApiError(404, 'order_not_found', `Order ${orderId} not found`);
  send(res, 200, order);
}

async function submitPick(req, res, orderId) {
  const session = authenticate(req);
  if (session.role !== 'picker') {
    throw new ApiError(403, 'forbidden', 'Your account is not allowed to confirm picks');
  }

  const body = await readJson(req);
  const { requestId, orderLineId, pickedQuantity } = body;

  if (typeof requestId !== 'string' || !requestId.trim()) {
    throw new ApiError(400, 'validation_error', 'requestId is required');
  }
  if (typeof orderLineId !== 'string' || !orderLineId.trim()) {
    throw new ApiError(400, 'validation_error', 'orderLineId is required');
  }
  if (body.orderId !== undefined && body.orderId !== orderId) {
    throw new ApiError(400, 'validation_error', 'orderId in the body does not match the URL');
  }
  if (typeof pickedQuantity !== 'number' || !Number.isInteger(pickedQuantity)) {
    throw new ApiError(400, 'validation_error', 'pickedQuantity must be a whole number');
  }
  if (pickedQuantity <= 0) {
    throw new ApiError(400, 'validation_error', 'pickedQuantity must be greater than 0');
  }

  const result = store.transaction(db, () => {
    // Idempotency: a requestId that was already applied is answered with the current order.
    const previous = q.pickByRequestId.get(requestId);
    if (previous) {
      const samePayload = previous.order_id === orderId
        && previous.order_line_id === orderLineId
        && previous.picked_quantity === pickedQuantity;
      if (!samePayload) {
        throw new ApiError(409, 'request_id_conflict',
          'This requestId was already used for a different pick. Generate a new requestId.');
      }
      return { order: loadOrder(orderId), replayed: true };
    }
    if (q.activityByRequestId.get(requestId)) {
      // Already used for an undo.
      throw new ApiError(409, 'request_id_conflict',
        'This requestId was already used for a different action. Generate a new requestId.');
    }

    const order = q.orderById.get(orderId);
    if (!order) throw new ApiError(404, 'order_not_found', `Order ${orderId} not found`);
    const line = q.lineInOrder.get(orderLineId, orderId);
    if (!line) throw new ApiError(404, 'line_not_found', `Order line ${orderLineId} not found in order ${orderId}`);

    if (order.status === 'COMPLETED') {
      throw new ApiError(409, 'order_completed', `Order ${orderId} is already completed`, { order: loadOrder(orderId) });
    }
    const remaining = line.required_quantity - line.picked_quantity;
    if (pickedQuantity > remaining) {
      // Usually means the app is showing stale quantities: refresh and try again.
      throw new ApiError(409, 'exceeds_remaining',
        `Cannot pick ${pickedQuantity}: only ${remaining} remaining for ${line.item_name}`,
        { remainingQuantity: remaining, order: loadOrder(orderId) });
    }

    const now = Date.now();
    q.addPicked.run(pickedQuantity, orderLineId);
    q.insertPick.run(requestId, orderId, orderLineId, pickedQuantity, session.user_id, now);
    q.insertActivity.run(requestId, 'PICK', orderId, orderLineId, session.user_id, pickedQuantity,
      line.picked_quantity, line.picked_quantity + pickedQuantity, now);
    q.setStatus.run(statusFor(q.linesByOrder.all(orderId)), orderId);
    return { order: loadOrder(orderId), replayed: false };
  });

  // Day 12 "uncertain outcome": the pick is saved, but the client never gets the answer.
  if (!result.replayed && chaos.pickAfterCommit && chaos.pickAfterCommitTimes !== 0) {
    if (chaos.pickAfterCommitTimes > 0) chaos.pickAfterCommitTimes -= 1;
    const mode = chaos.pickAfterCommit;
    if (chaos.pickAfterCommitTimes === 0) chaos.pickAfterCommit = null;
    console.log(`  chaos: pick ${requestId} committed, response withheld (${mode})`);
    if (mode === 'drop') return res.destroy();
    return hang(res);
  }

  send(res, 200, result.order, result.replayed ? { 'Idempotent-Replayed': 'true' } : {});
}

// Undo: puts everything picked on one line back, so its picked quantity returns to 0
// (whether the line was fully or partly picked). The order status is worked out again,
// so a COMPLETED order goes back to PICKING, or to PENDING if nothing else is picked.
async function undoPick(req, res, orderId) {
  const session = authenticate(req);
  if (session.role !== 'picker') {
    throw new ApiError(403, 'forbidden', 'Your account is not allowed to undo picks');
  }

  const body = await readJson(req);
  const { requestId, orderLineId } = body;

  if (typeof requestId !== 'string' || !requestId.trim()) {
    throw new ApiError(400, 'validation_error', 'requestId is required');
  }
  if (typeof orderLineId !== 'string' || !orderLineId.trim()) {
    throw new ApiError(400, 'validation_error', 'orderLineId is required');
  }
  if (body.orderId !== undefined && body.orderId !== orderId) {
    throw new ApiError(400, 'validation_error', 'orderId in the body does not match the URL');
  }

  const result = store.transaction(db, () => {
    // Idempotency, as for picks: a retried undo is answered with the current order.
    const previous = q.activityByRequestId.get(requestId);
    if (previous || q.pickByRequestId.get(requestId)) {
      const sameUndo = previous && previous.action === 'UNDO'
        && previous.order_id === orderId && previous.order_line_id === orderLineId;
      if (!sameUndo) {
        throw new ApiError(409, 'request_id_conflict',
          'This requestId was already used for a different action. Generate a new requestId.');
      }
      return { order: loadOrder(orderId), replayed: true };
    }

    const order = q.orderById.get(orderId);
    if (!order) throw new ApiError(404, 'order_not_found', `Order ${orderId} not found`);
    const line = q.lineInOrder.get(orderLineId, orderId);
    if (!line) throw new ApiError(404, 'line_not_found', `Order line ${orderLineId} not found in order ${orderId}`);

    if (line.picked_quantity === 0) {
      throw new ApiError(409, 'nothing_to_undo', `Nothing has been picked for ${line.item_name} yet`,
        { order: loadOrder(orderId) });
    }

    q.resetPicked.run(orderLineId);
    q.insertActivity.run(requestId, 'UNDO', orderId, orderLineId, session.user_id, line.picked_quantity,
      line.picked_quantity, 0, Date.now());
    q.setStatus.run(statusFor(q.linesByOrder.all(orderId)), orderId);
    return { order: loadOrder(orderId), replayed: false };
  });

  send(res, 200, result.order, result.replayed ? { 'Idempotent-Replayed': 'true' } : {});
}

// ---------------------------------------------------------------------------
// Activity log
// ---------------------------------------------------------------------------
const ACTIONS = ['PICK', 'UNDO'];
const DEFAULT_ACTIVITY_LIMIT = 100;
const MAX_ACTIVITY_LIMIT = 500;

// Reads the optional filters shared by both activity endpoints.
function activityFilters(url) {
  const filters = {};
  const orderLineId = url.searchParams.get('orderLineId');
  if (orderLineId) filters.orderLineId = orderLineId;
  const action = url.searchParams.get('action');
  if (action) {
    filters.action = action.toUpperCase();
    if (!ACTIONS.includes(filters.action)) {
      throw new ApiError(400, 'validation_error', `action must be one of ${ACTIONS.join(', ')}`);
    }
  }
  const username = url.searchParams.get('username');
  if (username) filters.username = username.trim().toLowerCase();
  const limit = url.searchParams.get('limit');
  filters.limit = DEFAULT_ACTIVITY_LIMIT;
  if (limit !== null) {
    const n = Number(limit);
    if (!Number.isInteger(n) || n < 1 || n > MAX_ACTIVITY_LIMIT) {
      throw new ApiError(400, 'validation_error', `limit must be a whole number from 1 to ${MAX_ACTIVITY_LIMIT}`);
    }
    filters.limit = n;
  }
  return filters;
}

function queryActivity({ orderId, orderLineId, action, username, limit }) {
  const where = [];
  const params = [];
  if (orderId) { where.push('a.order_id = ?'); params.push(orderId); }
  if (orderLineId) { where.push('a.order_line_id = ?'); params.push(orderLineId); }
  if (action) { where.push('a.action = ?'); params.push(action); }
  if (username) { where.push('u.username = ?'); params.push(username); }
  const sql = `${ACTIVITY_SELECT} ${where.length ? `WHERE ${where.join(' AND ')}` : ''} ${ACTIVITY_ORDER} LIMIT ?`;
  return db.prepare(sql).all(...params, limit).map(activityDto);
}

// GET /api/activity: every order, optional ?orderId=&orderLineId=&action=&username=&limit=
function listActivity(req, res, url) {
  authenticate(req);
  const filters = activityFilters(url);
  const orderId = url.searchParams.get('orderId');
  if (orderId) filters.orderId = orderId;
  send(res, 200, queryActivity(filters));
}

// GET /api/orders/{id}/activity: one order, same optional filters except orderId
function getOrderActivity(req, res, url, orderId) {
  authenticate(req);
  if (!q.orderById.get(orderId)) throw new ApiError(404, 'order_not_found', `Order ${orderId} not found`);
  send(res, 200, queryActivity({ ...activityFilters(url), orderId }));
}

// ---------------------------------------------------------------------------
// Mock controls (dev only)
// ---------------------------------------------------------------------------
const FAIL_MODES = ['401', '403', '409', '500', '503', 'timeout', 'drop'];
const AFTER_COMMIT_MODES = ['timeout', 'drop'];

async function setChaos(req, res) {
  const body = await readJson(req);
  if (body.times !== undefined && !(Number.isInteger(body.times) && (body.times === -1 || body.times >= 1))) {
    throw new ApiError(400, 'validation_error', 'times must be a positive whole number, or -1 for "until cleared"');
  }
  const next = { ...chaos };
  if (body.delayMs !== undefined) {
    if (!Number.isInteger(body.delayMs) || body.delayMs < 0) throw new ApiError(400, 'validation_error', 'delayMs must be a non-negative integer');
    next.delayMs = body.delayMs;
  }
  if (body.fail !== undefined) {
    if (body.fail !== null && !FAIL_MODES.includes(String(body.fail))) {
      throw new ApiError(400, 'validation_error', `fail must be one of ${FAIL_MODES.join(', ')} or null`);
    }
    next.fail = body.fail === null ? null : String(body.fail);
    next.failTimes = body.fail === null ? 0 : (body.times ?? 1);
  }
  if (body.pickAfterCommit !== undefined) {
    if (body.pickAfterCommit !== null && !AFTER_COMMIT_MODES.includes(body.pickAfterCommit)) {
      throw new ApiError(400, 'validation_error', `pickAfterCommit must be one of ${AFTER_COMMIT_MODES.join(', ')} or null`);
    }
    next.pickAfterCommit = body.pickAfterCommit;
    next.pickAfterCommitTimes = body.pickAfterCommit === null ? 0 : (body.times ?? 1);
  }
  chaos = next;
  send(res, 200, chaos);
}

async function applyChaos(res) {
  if (chaos.delayMs > 0) await sleep(chaos.delayMs);
  if (!chaos.fail || chaos.failTimes === 0) return false;
  const mode = chaos.fail;
  if (chaos.failTimes > 0) chaos.failTimes -= 1;
  if (chaos.failTimes === 0) chaos.fail = null;
  console.log(`  chaos: forced ${mode}`);
  switch (mode) {
    case 'timeout': hang(res); return true;
    case 'drop': res.destroy(); return true;
    case '401': sendError(res, new ApiError(401, 'token_expired', 'Your session has expired. Please log in again.')); return true;
    case '403': sendError(res, new ApiError(403, 'forbidden', 'You do not have access to this resource')); return true;
    case '409': sendError(res, new ApiError(409, 'conflict', 'The order changed on the server. Refresh and try again.')); return true;
    case '503': sendError(res, new ApiError(503, 'service_unavailable', 'Service temporarily unavailable. Try again shortly.')); return true;
    default: sendError(res, new ApiError(500, 'internal_error', 'Something went wrong on the server')); return true;
  }
}

// ---------------------------------------------------------------------------
// Router
// ---------------------------------------------------------------------------
async function route(req, res) {
  const url = new URL(req.url, 'http://localhost');
  const p = url.pathname.replace(/\/+$/, '') || '/';
  const m = req.method;

  if (m === 'GET' && p === '/health') return send(res, 200, { status: 'ok' });

  if (p.startsWith('/__mock')) {
    if (m === 'GET' && p === '/__mock/chaos') return send(res, 200, chaos);
    if (m === 'POST' && p === '/__mock/chaos') return setChaos(req, res);
    if (m === 'DELETE' && p === '/__mock/chaos') { chaos = { ...CHAOS_DEFAULTS }; return send(res, 200, chaos); }
    if (m === 'POST' && p === '/__mock/reset') {
      store.seed(db);
      chaos = { ...CHAOS_DEFAULTS };
      return send(res, 200, { status: 'reset', users: store.SEED_USERS.map((u) => u.username) });
    }
    if (m === 'POST' && p === '/__mock/expire-sessions') {
      q.expireAllSessions.run(Date.now() - 1);
      return send(res, 200, { status: 'all sessions expired' });
    }
    throw new ApiError(404, 'not_found', `No mock control at ${m} ${p}`);
  }

  if (p.startsWith('/api/')) {
    if (await applyChaos(res)) return;

    if (p === '/api/auth/login' && m === 'POST') return login(req, res);
    if (p === '/api/auth/logout' && m === 'POST') return logout(req, res);
    if (p === '/api/orders' && m === 'GET') return listOrders(req, res, url);

    let match = /^\/api\/orders\/([^/]+)$/.exec(p);
    if (match && m === 'GET') return getOrder(req, res, decodeURIComponent(match[1]));

    match = /^\/api\/orders\/([^/]+)\/picks$/.exec(p);
    if (match && m === 'POST') return submitPick(req, res, decodeURIComponent(match[1]));

    match = /^\/api\/orders\/([^/]+)\/undo$/.exec(p);
    if (match && m === 'POST') return undoPick(req, res, decodeURIComponent(match[1]));

    match = /^\/api\/orders\/([^/]+)\/activity$/.exec(p);
    if (match && m === 'GET') return getOrderActivity(req, res, url, decodeURIComponent(match[1]));

    if (p === '/api/activity' && m === 'GET') return listActivity(req, res, url);
  }

  throw new ApiError(404, 'not_found', `No route for ${m} ${p}`);
}

const server = http.createServer(async (req, res) => {
  const started = Date.now();
  res.on('finish', () => {
    console.log(`${req.method} ${req.url} -> ${res.statusCode} (${Date.now() - started} ms)`);
  });
  try {
    await route(req, res);
  } catch (err) {
    if (err instanceof ApiError) return sendError(res, err);
    console.error(err);
    sendError(res, new ApiError(500, 'internal_error', 'Something went wrong on the server'));
  }
});

server.listen(PORT, HOST, () => {
  const lan = Object.values(os.networkInterfaces()).flat()
    .find((i) => i && i.family === 'IPv4' && !i.internal);
  console.log(`Mock warehouse API listening on port ${PORT}`);
  console.log(`  This machine:      http://localhost:${PORT}/`);
  console.log(`  Android emulator:  http://10.0.2.2:${PORT}/`);
  if (lan) console.log(`  Phone on same LAN: http://${lan.address}:${PORT}/`);
  console.log(`  Database:          ${store.DB_PATH}`);
  console.log(`  Logins:            ${store.SEED_USERS.map((u) => `${u.username} (${u.role})`).join(', ')}, password "password123"`);
});

function shutdown() {
  server.close(() => { db.close(); process.exit(0); });
  setTimeout(() => process.exit(0), 1000).unref();
}
process.on('SIGINT', shutdown);
process.on('SIGTERM', shutdown);
