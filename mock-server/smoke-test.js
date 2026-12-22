// End-to-end check of the mock API. Start the server first (`npm start`), then `npm test`.
// It resets the database at the start and at the end.

const BASE = process.env.BASE_URL || 'http://localhost:3000';
let passed = 0;
let failed = 0;

async function call(method, path, { token, body } = {}) {
  const res = await fetch(BASE + path, {
    method,
    headers: {
      ...(body !== undefined ? { 'Content-Type': 'application/json' } : {}),
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
    },
    body: body !== undefined ? JSON.stringify(body) : undefined,
    signal: AbortSignal.timeout(3000),
  });
  const text = await res.text();
  return { status: res.status, headers: res.headers, json: text ? JSON.parse(text) : null };
}

function check(name, ok, info) {
  if (ok) { passed += 1; console.log(`  ok   ${name}`); }
  else { failed += 1; console.log(`  FAIL ${name}`, info === undefined ? '' : JSON.stringify(info)); }
}

const line = (order, id) => order.lines.find((l) => l.id === id);
const pick = (token, orderId, orderLineId, pickedQuantity, requestId = crypto.randomUUID()) =>
  call('POST', `/api/orders/${orderId}/picks`, { token, body: { requestId, orderId, orderLineId, pickedQuantity } });
const undo = (token, orderId, orderLineId, requestId = crypto.randomUUID()) =>
  call('POST', `/api/orders/${orderId}/undo`, { token, body: { requestId, orderId, orderLineId } });

async function main() {
  await call('POST', '/__mock/reset');

  console.log('Auth');
  let r = await call('POST', '/api/auth/login', { body: { username: 'picker@example.com', password: 'password123' } });
  check('login with valid credentials -> 200 + access_token', r.status === 200 && r.json.access_token && r.json.token_type === 'Bearer', r);
  const token = r.json.access_token;
  check('login body has only LoginResponseDto fields (strict kotlinx Json)',
    JSON.stringify(Object.keys(r.json).sort()) === '["access_token","token_type"]', Object.keys(r.json));
  r = await call('POST', '/api/auth/login', { body: { email: 'picker@example.com', password: 'password123' } });
  check('login accepts "email" as an alias of "username"', r.status === 200, r);
  r = await call('POST', '/api/auth/login', { body: { username: 'picker@example.com', password: 'wrongpass' } });
  check('wrong password -> 401 invalid_credentials', r.status === 401 && r.json.error === 'invalid_credentials', r);
  r = await call('POST', '/api/auth/login', { body: {} });
  check('missing fields -> 400', r.status === 400, r);
  r = await call('GET', '/api/orders');
  check('no token -> 401 missing_token', r.status === 401 && r.json.error === 'missing_token', r);
  r = await call('GET', '/api/orders', { token: 'garbage' });
  check('bad token -> 401 invalid_token', r.status === 401 && r.json.error === 'invalid_token', r);

  console.log('Orders');
  r = await call('GET', '/api/orders', { token });
  check('list orders -> 200 with 5 seeded orders', r.status === 200 && Array.isArray(r.json) && r.json.length === 5, r.json?.length);
  const o1002 = r.json.find((o) => o.id === 'ORD-1002');
  const orderKeys = ['creationDate', 'deliveryDate', 'id', 'lines', 'status'];
  const lineKeys = ['id', 'itemName', 'location', 'pickedQuantity', 'price', 'requiredQuantity'];
  check('order JSON has only Order/OrderLine fields', r.json.every((o) =>
    JSON.stringify(Object.keys(o).sort()) === JSON.stringify(orderKeys)
    && o.lines.every((l) => JSON.stringify(Object.keys(l).sort()) === JSON.stringify(lineKeys))));
  check('ORD-1002 matches SampleOrders (PICKING, LINE-201 6/10, dates as millis)',
    o1002 && o1002.status === 'PICKING' && line(o1002, 'LINE-201').pickedQuantity === 6
    && o1002.creationDate === 1733990400000, o1002);
  r = await call('GET', '/api/orders?status=completed', { token });
  check('status filter -> only COMPLETED', r.status === 200 && r.json.length === 1 && r.json[0].id === 'ORD-1003', r.json);
  r = await call('GET', '/api/orders?status=bogus', { token });
  check('bad status filter -> 400', r.status === 400, r);
  r = await call('GET', '/api/orders/ORD-1001', { token });
  check('order detail -> 200 with 3 lines', r.status === 200 && r.json.lines.length === 3, r);
  r = await call('GET', '/api/orders/ORD-9999', { token });
  check('unknown order -> 404 order_not_found', r.status === 404 && r.json.error === 'order_not_found', r);

  console.log('Picking');
  r = await pick(token, 'ORD-1001', 'LINE-101', 2);
  check('first pick on ORD-1001 -> 200, PENDING becomes PICKING', r.status === 200 && r.json.status === 'PICKING' && line(r.json, 'LINE-101').pickedQuantity === 2, r);
  r = await call('GET', '/api/orders/ORD-1001', { token });
  check('GET after pick shows the new quantity', line(r.json, 'LINE-101').pickedQuantity === 2, r.json);
  r = await pick(token, 'ORD-1001', 'LINE-101', 0);
  check('zero quantity -> 400', r.status === 400, r);
  r = await pick(token, 'ORD-1001', 'LINE-101', -3);
  check('negative quantity -> 400', r.status === 400, r);
  r = await pick(token, 'ORD-1001', 'LINE-101', 1.5);
  check('fractional quantity -> 400', r.status === 400, r);
  r = await pick(token, 'ORD-1001', 'LINE-101', 4);
  check('more than remaining (3) -> 409 exceeds_remaining with remainingQuantity', r.status === 409 && r.json.error === 'exceeds_remaining' && r.json.details.remainingQuantity === 3, r);
  r = await pick(token, 'ORD-1001', 'LINE-999', 1);
  check('unknown line -> 404 line_not_found', r.status === 404 && r.json.error === 'line_not_found', r);
  r = await pick(token, 'ORD-1003', 'LINE-301', 1);
  check('pick on a COMPLETED order -> 409 order_completed', r.status === 409 && r.json.error === 'order_completed', r);

  const requestId = crypto.randomUUID();
  r = await pick(token, 'ORD-1001', 'LINE-102', 5, requestId);
  const r2 = await pick(token, 'ORD-1001', 'LINE-102', 5, requestId);
  check('same requestId twice -> both 200, counted once', r.status === 200 && r2.status === 200
    && line(r2.json, 'LINE-102').pickedQuantity === 5 && r2.headers.get('idempotent-replayed') === 'true', r2);
  r = await pick(token, 'ORD-1001', 'LINE-102', 1, requestId);
  check('same requestId with different payload -> 409 request_id_conflict', r.status === 409 && r.json.error === 'request_id_conflict', r);

  r = await pick(token, 'ORD-1002', 'LINE-201', 4);
  check('picking the last remaining line completes ORD-1002', r.status === 200 && r.json.status === 'COMPLETED', r);

  r = await call('POST', '/api/auth/login', { body: { username: 'viewer@example.com', password: 'password123' } });
  const viewerToken = r.json.access_token;
  r = await pick(viewerToken, 'ORD-1004', 'LINE-401', 1);
  check('viewer account picking -> 403 forbidden', r.status === 403 && r.json.error === 'forbidden', r);

  console.log('Undo');
  // State here: ORD-1001 LINE-101 2/5, LINE-102 5/12 (PICKING); ORD-1002 fully picked (COMPLETED).
  r = await undo(token, 'ORD-1001', 'LINE-101');
  check('undo a partly picked line -> 200, picked back to 0, order stays PICKING',
    r.status === 200 && line(r.json, 'LINE-101').pickedQuantity === 0 && line(r.json, 'LINE-102').pickedQuantity === 5
    && r.json.status === 'PICKING', r);
  r = await undo(token, 'ORD-1001', 'LINE-102');
  check('undo the last picked line -> order back to PENDING', r.status === 200 && r.json.status === 'PENDING'
    && line(r.json, 'LINE-102').pickedQuantity === 0, r);
  r = await undo(token, 'ORD-1001', 'LINE-102');
  check('undo a line with nothing picked -> 409 nothing_to_undo', r.status === 409 && r.json.error === 'nothing_to_undo'
    && r.json.details.order.id === 'ORD-1001', r);
  const undoId = crypto.randomUUID();
  r = await undo(token, 'ORD-1002', 'LINE-201', undoId);
  check('undo a fully picked line on a COMPLETED order -> 0 picked, order back to PICKING',
    r.status === 200 && line(r.json, 'LINE-201').pickedQuantity === 0 && r.json.status === 'PICKING', r);
  r = await undo(token, 'ORD-1002', 'LINE-201', undoId);
  check('same undo requestId again -> 200 replayed', r.status === 200 && r.headers.get('idempotent-replayed') === 'true', r);
  r = await undo(token, 'ORD-1002', 'LINE-202', undoId);
  check('undo requestId reused for another line -> 409 request_id_conflict', r.status === 409 && r.json.error === 'request_id_conflict', r);
  r = await pick(token, 'ORD-1002', 'LINE-201', 1, undoId);
  check('undo requestId reused for a pick -> 409 request_id_conflict', r.status === 409 && r.json.error === 'request_id_conflict', r);
  r = await undo(token, 'ORD-1001', 'LINE-102', requestId);
  check('pick requestId reused for an undo -> 409 request_id_conflict', r.status === 409 && r.json.error === 'request_id_conflict', r);
  r = await call('POST', '/api/orders/ORD-1002/undo', { token, body: { orderLineId: 'LINE-202' } });
  check('undo without requestId -> 400', r.status === 400 && r.json.error === 'validation_error', r);
  r = await undo(token, 'ORD-1002', 'LINE-999');
  check('undo an unknown line -> 404 line_not_found', r.status === 404 && r.json.error === 'line_not_found', r);
  r = await undo(viewerToken, 'ORD-1002', 'LINE-202');
  check('viewer account undoing -> 403 forbidden', r.status === 403 && r.json.error === 'forbidden', r);

  console.log('Activity log');
  r = await call('GET', '/api/orders/ORD-1002/activity', { token });
  const latest = r.json?.[0];
  check('order activity -> newest first: the UNDO just made, with user, quantities and time',
    r.status === 200 && latest.action === 'UNDO' && latest.orderId === 'ORD-1002' && latest.orderLineId === 'LINE-201'
    && latest.itemName === 'Industrial Safety Gloves' && latest.username === 'picker@example.com'
    && latest.quantity === 10 && latest.pickedBefore === 10 && latest.pickedAfter === 0
    && Math.abs(latest.createdAt - Date.now()) < 60_000, latest);
  check('ORD-1002 log = 4 seeded entries + 1 pick + 1 undo (replays are not logged again)',
    r.json.length === 6 && r.json[1].action === 'PICK' && r.json[1].quantity === 4, r.json.length);
  r = await call('GET', '/api/orders/ORD-1001/activity?action=pick', { token });
  check('pick on ORD-1001 was logged (filter ?action=pick)', r.status === 200
    && r.json.some((a) => a.orderLineId === 'LINE-102' && a.quantity === 5 && a.pickedBefore === 0 && a.pickedAfter === 5), r.json);
  r = await call('GET', '/api/activity?action=UNDO&username=picker2@example.com', { token });
  check('seeded history: picker2 made 2 undos', r.status === 200 && r.json.length === 2
    && r.json.every((a) => a.action === 'UNDO' && a.username === 'picker2@example.com'), r.json);
  r = await call('GET', '/api/activity?orderId=ORD-1003&limit=1', { token: viewerToken });
  check('viewer can read the log; ?orderId and ?limit work', r.status === 200 && r.json.length === 1
    && r.json[0].orderId === 'ORD-1003', r);
  r = await call('GET', '/api/activity?action=delete', { token });
  check('bad action filter -> 400', r.status === 400, r);
  r = await call('GET', '/api/orders/ORD-9999/activity', { token });
  check('activity of an unknown order -> 404', r.status === 404 && r.json.error === 'order_not_found', r);

  console.log('Uncertain POST (pick saved, response lost)');
  await call('POST', '/__mock/chaos', { body: { pickAfterCommit: 'drop' } });
  const lostId = crypto.randomUUID();
  let lost = false;
  try { await pick(token, 'ORD-1004', 'LINE-401', 2, lostId); } catch { lost = true; }
  check('response is lost (connection dropped)', lost);
  r = await call('GET', '/api/orders/ORD-1004', { token });
  check('refresh shows the pick was saved anyway', line(r.json, 'LINE-401').pickedQuantity === 2, r.json);
  r = await pick(token, 'ORD-1004', 'LINE-401', 2, lostId);
  check('retry with the same requestId does not double-pick', r.status === 200 && line(r.json, 'LINE-401').pickedQuantity === 2, r.json);

  console.log('Failure simulation');
  await call('POST', '/__mock/chaos', { body: { fail: '503' } });
  r = await call('GET', '/api/orders', { token });
  check('forced 503 on the next request', r.status === 503, r);
  r = await call('GET', '/api/orders', { token });
  check('...and only the next one', r.status === 200, r.status);
  await call('POST', '/__mock/chaos', { body: { fail: 'timeout' } });
  let timedOut = false;
  try { await call('GET', '/api/orders', { token }); } catch (e) { timedOut = e.name === 'TimeoutError'; }
  check('forced timeout -> client times out', timedOut);

  await call('POST', '/__mock/expire-sessions');
  r = await call('GET', '/api/orders', { token });
  check('expired session -> 401 token_expired', r.status === 401 && r.json.error === 'token_expired', r);

  r = await call('POST', '/api/auth/login', { body: { username: 'picker@example.com', password: 'password123' } });
  const t2 = r.json.access_token;
  r = await call('POST', '/api/auth/logout', { token: t2 });
  check('logout -> 204', r.status === 204, r);
  r = await call('GET', '/api/orders', { token: t2 });
  check('token is unusable after logout -> 401', r.status === 401, r);

  console.log('Reset');
  await call('POST', '/__mock/reset');
  r = await call('POST', '/api/auth/login', { body: { username: 'picker@example.com', password: 'password123' } });
  r = await call('GET', '/api/orders/ORD-1001', { token: r.json.access_token });
  check('reset restores seed quantities', r.json.status === 'PENDING' && line(r.json, 'LINE-101').pickedQuantity === 0, r.json);
  r = await call('POST', '/api/auth/login', { body: { username: 'picker2@example.com', password: 'password123' } });
  r = await call('GET', '/api/activity', { token: r.json.access_token });
  check('reset restores the 8 seeded activity entries (picker2 can log in)', r.status === 200 && r.json.length === 8, r.json?.length);

  console.log(`\n${passed} passed, ${failed} failed`);
  process.exit(failed ? 1 : 0);
}

main().catch((err) => {
  console.error(`Could not reach ${BASE}. Is the server running (npm start)?\n`, err.message);
  process.exit(1);
});
