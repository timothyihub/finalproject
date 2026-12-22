// SQLite storage for the mock warehouse API.
// Uses Node's built-in node:sqlite (Node 22.13+ / 24), so there is nothing to install.

const { DatabaseSync } = require('node:sqlite');
const crypto = require('node:crypto');
const fs = require('node:fs');
const path = require('node:path');

const DB_PATH = process.env.DB_PATH || path.join(__dirname, 'data', 'warehouse.db');

const SCHEMA = `
CREATE TABLE IF NOT EXISTS users (
  id            INTEGER PRIMARY KEY,
  username      TEXT NOT NULL UNIQUE,
  password_hash TEXT NOT NULL,
  role          TEXT NOT NULL CHECK (role IN ('picker', 'viewer'))
);

CREATE TABLE IF NOT EXISTS sessions (
  token      TEXT PRIMARY KEY,
  user_id    INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  expires_at INTEGER NOT NULL            -- epoch millis
);

CREATE TABLE IF NOT EXISTS orders (
  id            TEXT PRIMARY KEY,
  status        TEXT NOT NULL CHECK (status IN ('PENDING', 'PICKING', 'COMPLETED')),
  creation_date INTEGER NOT NULL,        -- epoch millis
  delivery_date INTEGER NOT NULL         -- epoch millis
);

CREATE TABLE IF NOT EXISTS order_lines (
  id                TEXT PRIMARY KEY,
  order_id          TEXT NOT NULL REFERENCES orders(id) ON DELETE CASCADE,
  position          INTEGER NOT NULL,
  item_name         TEXT NOT NULL,
  location          TEXT NOT NULL,
  required_quantity INTEGER NOT NULL CHECK (required_quantity > 0),
  picked_quantity   INTEGER NOT NULL DEFAULT 0
                    CHECK (picked_quantity >= 0 AND picked_quantity <= required_quantity),
  price             REAL NOT NULL
);

-- Every accepted pick, keyed by the client's requestId (idempotency key).
CREATE TABLE IF NOT EXISTS picks (
  request_id      TEXT PRIMARY KEY,
  order_id        TEXT NOT NULL REFERENCES orders(id) ON DELETE CASCADE,
  order_line_id   TEXT NOT NULL REFERENCES order_lines(id) ON DELETE CASCADE,
  picked_quantity INTEGER NOT NULL,
  user_id         INTEGER NOT NULL REFERENCES users(id),
  created_at      INTEGER NOT NULL
);

-- Who picked or undid what, on which order line, and when. One row per accepted PICK or UNDO.
CREATE TABLE IF NOT EXISTS order_activity_log (
  id            INTEGER PRIMARY KEY,
  request_id    TEXT UNIQUE,              -- the client's requestId; NULL for seeded history
  action        TEXT NOT NULL CHECK (action IN ('PICK', 'UNDO')),
  order_id      TEXT NOT NULL REFERENCES orders(id) ON DELETE CASCADE,
  order_line_id TEXT NOT NULL REFERENCES order_lines(id) ON DELETE CASCADE,
  user_id       INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  quantity      INTEGER NOT NULL CHECK (quantity > 0), -- units picked (PICK) or put back (UNDO)
  picked_before INTEGER NOT NULL,
  picked_after  INTEGER NOT NULL,
  created_at    INTEGER NOT NULL          -- epoch millis
);
CREATE INDEX IF NOT EXISTS idx_activity_order ON order_activity_log (order_id, created_at);
`;

// Same IDs, quantities, prices and timestamps as SampleOrders.kt, plus two extra orders.
const SEED_ORDERS = [
  {
    id: 'ORD-1001', status: 'PENDING', creationDate: 1734076800000, deliveryDate: 1734249600000,
    lines: [
      { id: 'LINE-101', itemName: 'Wireless Barcode Scanner', location: 'Aisle 1 - Shelf B2', requiredQuantity: 5, pickedQuantity: 0, price: 85.0 },
      { id: 'LINE-102', itemName: 'Thermal Shipping Labels (Roll)', location: 'Aisle 2 - Bin A4', requiredQuantity: 12, pickedQuantity: 0, price: 14.5 },
      { id: 'LINE-103', itemName: 'Heavy-Duty Packing Tape', location: 'Aisle 3 - Rack C1', requiredQuantity: 8, pickedQuantity: 0, price: 4.25 },
    ],
  },
  {
    id: 'ORD-1002', status: 'PICKING', creationDate: 1733990400000, deliveryDate: 1734163200000,
    lines: [
      { id: 'LINE-201', itemName: 'Industrial Safety Gloves', location: 'Aisle 4 - Bin D2', requiredQuantity: 10, pickedQuantity: 6, price: 12.0 },
      { id: 'LINE-202', itemName: 'Cardboard Box (Medium)', location: 'Aisle 5 - Pallet A1', requiredQuantity: 20, pickedQuantity: 20, price: 1.8 },
    ],
  },
  {
    id: 'ORD-1003', status: 'COMPLETED', creationDate: 1733904000000, deliveryDate: 1734076800000,
    lines: [
      { id: 'LINE-301', itemName: 'Bubble Wrap Roll (50m)', location: 'Aisle 6 - Rack B3', requiredQuantity: 4, pickedQuantity: 4, price: 22.0 },
    ],
  },
  {
    id: 'ORD-1004', status: 'PENDING', creationDate: 1734163200000, deliveryDate: 1734422400000,
    lines: [
      { id: 'LINE-401', itemName: 'Pallet Stretch Wrap', location: 'Aisle 7 - Rack A2', requiredQuantity: 6, pickedQuantity: 0, price: 18.75 },
      { id: 'LINE-402', itemName: 'Box Cutter', location: 'Aisle 3 - Bin C4', requiredQuantity: 3, pickedQuantity: 0, price: 6.4 },
      { id: 'LINE-403', itemName: 'Fragile Warning Stickers (Pack)', location: 'Aisle 2 - Bin A6', requiredQuantity: 15, pickedQuantity: 0, price: 3.1 },
      { id: 'LINE-404', itemName: 'Hand Truck', location: 'Aisle 8 - Floor 1', requiredQuantity: 1, pickedQuantity: 0, price: 129.0 },
    ],
  },
  {
    id: 'ORD-1005', status: 'PENDING', creationDate: 1734249600000, deliveryDate: 1734508800000,
    lines: [
      { id: 'LINE-501', itemName: 'Label Printer Ribbon', location: 'Aisle 2 - Bin B1', requiredQuantity: 2, pickedQuantity: 0, price: 27.5 },
    ],
  },
];

// Both passwords pass the app's own check (email contains "@", password >= 8 chars).
const SEED_USERS = [
  { username: 'picker@example.com', password: 'password123', role: 'picker' },
  { username: 'picker2@example.com', password: 'password123', role: 'picker' },
  { username: 'viewer@example.com', password: 'password123', role: 'viewer' },
];

// Activity history that leads exactly to the seeded picked quantities above.
// ORD-1001 shows a pick that was undone (so it is back to PENDING with 0 picked),
// ORD-1002 shows an undo followed by a re-pick, ORD-1003 shows a line picked in two goes.
const SEED_ACTIVITY = [
  { action: 'PICK', orderId: 'ORD-1003', lineId: 'LINE-301', user: 'picker@example.com',  quantity: 3,  before: 0, after: 3,  at: 1733911200000 },
  { action: 'PICK', orderId: 'ORD-1003', lineId: 'LINE-301', user: 'picker@example.com',  quantity: 1,  before: 3, after: 4,  at: 1733911800000 },
  { action: 'PICK', orderId: 'ORD-1002', lineId: 'LINE-202', user: 'picker@example.com',  quantity: 20, before: 0, after: 20, at: 1733994000000 },
  { action: 'PICK', orderId: 'ORD-1002', lineId: 'LINE-201', user: 'picker@example.com',  quantity: 4,  before: 0, after: 4,  at: 1733994900000 },
  { action: 'UNDO', orderId: 'ORD-1002', lineId: 'LINE-201', user: 'picker2@example.com', quantity: 4,  before: 4, after: 0,  at: 1733995800000 },
  { action: 'PICK', orderId: 'ORD-1002', lineId: 'LINE-201', user: 'picker2@example.com', quantity: 6,  before: 0, after: 6,  at: 1733996700000 },
  { action: 'PICK', orderId: 'ORD-1001', lineId: 'LINE-101', user: 'picker2@example.com', quantity: 2,  before: 0, after: 2,  at: 1734087600000 },
  { action: 'UNDO', orderId: 'ORD-1001', lineId: 'LINE-101', user: 'picker2@example.com', quantity: 2,  before: 2, after: 0,  at: 1734087900000 },
];

function hashPassword(password) {
  const salt = crypto.randomBytes(16);
  const hash = crypto.scryptSync(password, salt, 32);
  return `${salt.toString('hex')}:${hash.toString('hex')}`;
}

function verifyPassword(password, stored) {
  const [saltHex, hashHex] = stored.split(':');
  const expected = Buffer.from(hashHex, 'hex');
  const actual = crypto.scryptSync(password, Buffer.from(saltHex, 'hex'), expected.length);
  return crypto.timingSafeEqual(actual, expected);
}

function open() {
  if (DB_PATH !== ':memory:') fs.mkdirSync(path.dirname(DB_PATH), { recursive: true });
  const db = new DatabaseSync(DB_PATH);
  db.exec('PRAGMA foreign_keys = ON; PRAGMA journal_mode = WAL;');
  db.exec(SCHEMA);
  const { n } = db.prepare('SELECT COUNT(*) AS n FROM users').get();
  if (n === 0) seed(db);
  return db;
}

function transaction(db, fn) {
  db.exec('BEGIN IMMEDIATE');
  try {
    const result = fn();
    db.exec('COMMIT');
    return result;
  } catch (err) {
    db.exec('ROLLBACK');
    throw err;
  }
}

// Wipes everything (users, sessions, orders, picks, activity) and loads the seed data again.
function seed(db) {
  transaction(db, () => {
    db.exec(`DELETE FROM order_activity_log; DELETE FROM picks; DELETE FROM sessions;
             DELETE FROM order_lines; DELETE FROM orders; DELETE FROM users;`);
    const insertUser = db.prepare('INSERT INTO users (username, password_hash, role) VALUES (?, ?, ?)');
    for (const u of SEED_USERS) insertUser.run(u.username, hashPassword(u.password), u.role);

    const insertOrder = db.prepare('INSERT INTO orders (id, status, creation_date, delivery_date) VALUES (?, ?, ?, ?)');
    const insertLine = db.prepare(`INSERT INTO order_lines
      (id, order_id, position, item_name, location, required_quantity, picked_quantity, price)
      VALUES (?, ?, ?, ?, ?, ?, ?, ?)`);
    for (const o of SEED_ORDERS) {
      insertOrder.run(o.id, o.status, o.creationDate, o.deliveryDate);
      o.lines.forEach((l, i) =>
        insertLine.run(l.id, o.id, i, l.itemName, l.location, l.requiredQuantity, l.pickedQuantity, l.price));
    }

    const userId = db.prepare('SELECT id FROM users WHERE username = ?');
    const insertActivity = db.prepare(`INSERT INTO order_activity_log
      (request_id, action, order_id, order_line_id, user_id, quantity, picked_before, picked_after, created_at)
      VALUES (NULL, ?, ?, ?, ?, ?, ?, ?, ?)`);
    for (const a of SEED_ACTIVITY) {
      insertActivity.run(a.action, a.orderId, a.lineId, userId.get(a.user).id, a.quantity, a.before, a.after, a.at);
    }
  });
}

// Empties the order list (with its lines, picks and activity log). Users and sessions are kept, so logins still work.
// Returns how many orders were removed.
function clearOrders(db) {
  return transaction(db, () => {
    db.exec('DELETE FROM order_activity_log; DELETE FROM picks; DELETE FROM order_lines;');
    return Number(db.prepare('DELETE FROM orders').run().changes);
  });
}

module.exports = { open, seed, clearOrders, transaction, verifyPassword, DB_PATH, SEED_USERS };
