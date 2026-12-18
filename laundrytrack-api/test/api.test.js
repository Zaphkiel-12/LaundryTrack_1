// Runs the SRS rules against a real MySQL: npm test
// Uses its own database (laundrytrack_test), so the shop data is never touched.
process.env.DB_NAME = 'laundrytrack_test';
process.env.SMS_ENABLED = 'true';
process.env.SEMAPHORE_API_KEY = 'test';
process.env.BACKUP_ENABLED = 'false';

const { test, before, after } = require('node:test');
const assert = require('node:assert/strict');
const fs = require('fs');
const http = require('http');
const path = require('path');
const mysql = require('mysql2/promise');

let api, fakeSms, base, pool, sms, admin, maria;
let smsMode = 'ok';
const sent = [];

async function call(method, url, body, token) {
  const res = await fetch(base + url, {
    method,
    headers: { 'Content-Type': 'application/json', ...(token ? { Authorization: `Bearer ${token}` } : {}) },
    body: body ? JSON.stringify(body) : undefined,
  });
  return { status: res.status, body: await res.json() };
}
const login = async (email, password) => (await call('POST', '/auth/login', { email, password })).body.token;
const newOrder = async (token, body) => (await call('POST', '/orders', { items: [{ service_id: 1, quantity: 2 }], ...body }, token)).body;
const move = (id, status, token = admin, reason) => call('PATCH', `/orders/${id}/status`, { status, reason }, token);

before(async () => {
  fakeSms = http.createServer((req, res) => {
    let b = '';
    req.on('data', (d) => { b += d; });
    req.on('end', () => {
      sent.push(new URLSearchParams(b));
      res.statusCode = smsMode === 'ok' ? 200 : 500;
      res.end(JSON.stringify(smsMode === 'ok' ? [{ message_id: 777 }] : {}));
    });
  });
  await new Promise((r) => fakeSms.listen(0, r));
  process.env.SMS_API_URL = `http://localhost:${fakeSms.address().port}`;

  const config = require('../src/config');
  const { database, ...server } = config.db;
  const sql = fs.readFileSync(path.join(__dirname, '../../database/laundrytrack.sql'), 'utf8')
    .replace('EXISTS laundrytrack ', 'EXISTS laundrytrack_test ').replace('USE laundrytrack;', 'USE laundrytrack_test;');
  const conn = await mysql.createConnection({ ...server, multipleStatements: true });
  await conn.query(sql);
  await conn.end();

  pool = require('../src/config/db').pool;
  sms = require('../src/utils/sms');
  api = require('../src/app').listen(0);
  base = `http://localhost:${api.address().port}/api/v1`;
  admin = await login('admin@laundrytrack.local', 'admin123');
  maria = await login('maria@example.com', 'maria1234');
});

after(async () => {
  await pool?.query('DROP DATABASE laundrytrack_test');
  await pool?.end();
  api?.close();
  fakeSms?.close();
});

test('the database has exactly the 10 tables of the ERD', async () => {
  const [rows] = await pool.query('SHOW TABLES');
  assert.deepEqual(rows.map((r) => Object.values(r)[0]).sort(), ['customers', 'inventory_items', 'order_items',
    'order_status_history', 'orders', 'payments', 'services', 'sms_logs', 'supply_usage', 'users']);
});

test('the OpenAPI file lists 29 endpoints and every one exists', async () => {
  const doc = require('../src/openapi');
  const all = Object.entries(doc.paths).flatMap(([p, ops]) => Object.keys(ops).map((m) => [m.toUpperCase(), p]));
  assert.equal(all.length, 29);
  for (const [m, p] of all) {
    const r = await call(m, p.replace('{id}', '999999'), m === 'GET' || m === 'DELETE' ? null : {}, admin);
    assert.notEqual(r.body.error?.message, 'Route not found', `${m} ${p}`);
    assert.ok(r.status < 500, `${m} ${p} gave ${r.status}`);
  }
});

test('FR-01, NFR-03, NFR-07: register needs consent and stores a bcrypt hash', async () => {
  const body = { full_name: 'Ana Reyes', email: 'ana@example.com', password: 'password1', mobile_number: '09171111111' };
  assert.equal((await call('POST', '/auth/register', body)).status, 400);
  assert.equal((await call('POST', '/auth/register', { ...body, consent: true })).status, 201);
  assert.equal((await call('POST', '/auth/register', { ...body, consent: true })).status, 409);
  const [[u]] = await pool.query("SELECT password_hash FROM users WHERE email = 'ana@example.com'");
  assert.match(u.password_hash, /^\$2[aby]\$1\d\$/);
  const [[c]] = await pool.query("SELECT consent_at FROM customers WHERE full_name = 'Ana Reyes'");
  assert.ok(c.consent_at);
});

test('NFR-04: a token is required and lasts 8 hours', async () => {
  const r = await call('GET', '/orders');
  assert.equal(r.status, 401);
  assert.equal(r.body.error.code, 'UNAUTHORIZED');
  const p = JSON.parse(Buffer.from(admin.split('.')[1], 'base64url'));
  assert.equal(p.exp - p.iat, 8 * 3600);
});

test('NFR-05: customers get 403 for records of others and for staff pages', async () => {
  const ana = await login('ana@example.com', 'password1');
  for (const url of ['/orders/1', '/orders/1/history', '/customers/1', '/customers', '/inventory-items', '/users/staff']) {
    assert.equal((await call('GET', url, null, ana)).status, 403, url);
  }
  assert.equal((await move(1, 'Cancelled', ana, 'x')).status, 403);
  assert.equal((await call('GET', '/orders', null, ana)).body.data.length, 0);
});

test('FR-05: a customer edits the own profile', async () => {
  const r = await call('PATCH', '/customers/me', { address: 'Calamba', mobile_number: '09170000009' }, maria);
  assert.equal(r.status, 200);
  assert.equal((await call('GET', '/customers/1', null, maria)).body.address, 'Calamba');
});

test('FR-12, FR-13, FR-15, FR-10: create, edit, and keep the old price', async () => {
  const o = await newOrder(maria, { remarks: 'No bleach' });
  assert.match(o.order_no, /^LO-\d{4}-\d{5}$/);
  assert.equal(o.status, 'Received');
  assert.equal(o.total_amount, 90);
  assert.equal(o.remarks, 'No bleach');
  await call('PATCH', '/services/1', { price: 99 }, admin);
  assert.equal((await call('PATCH', `/orders/${o.id}`, { items: [] }, maria)).status, 403);
  const e = await call('PATCH', `/orders/${o.id}`, { items: [{ service_id: 1, quantity: 3 }, { service_id: 2, quantity: 1 }] }, admin);
  assert.equal(e.body.total_amount, 3 * 45 + 150);
  await call('PATCH', '/services/1', { price: 45 }, admin);
  assert.equal((await call('POST', '/orders', { items: [{ service_id: 2, quantity: 1.5 }] }, maria)).status, 400);
});

test('FR-11: a deleted service is hidden from new orders but kept in old ones', async () => {
  const s = (await call('POST', '/services', { name: 'Curtains', unit: 'piece', price: 80 }, admin)).body;
  const o = await newOrder(maria, { items: [{ service_id: s.id, quantity: 1 }] });
  await call('DELETE', `/services/${s.id}`, null, admin);
  assert.equal((await call('POST', '/orders', { items: [{ service_id: s.id, quantity: 1 }] }, maria)).status, 400);
  assert.equal((await call('GET', `/orders/${o.id}`, null, maria)).body.items[0].service_name, 'Curtains');
});

test('FR-18 to FR-26: full process, sequence, SMS, must be Paid, receipt', async () => {
  const o = await newOrder(admin, { customer_id: 1 });
  assert.equal((await move(o.id, 'Drying')).status, 409);
  assert.equal((await move(o.id, 'Washing', maria)).status, 403);
  for (const s of ['Washing', 'Drying', 'Folding']) assert.equal((await move(o.id, s)).status, 200);
  assert.equal((await move(o.id, 'Cancelled', admin, 'late')).status, 409);
  sent.length = 0;
  const ready = await move(o.id, 'Ready for Pickup');
  assert.equal(ready.body.sms, 'sent');
  assert.equal(sent[0].get('message'), `Hi Maria, your laundry order ${o.order_no} is ready for pickup.`);
  assert.equal(sent[0].get('number'), '09170000009');

  assert.equal((await move(o.id, 'Completed')).status, 409);
  assert.equal((await call('POST', `/orders/${o.id}/payments`, { amount: 90 }, maria)).status, 403);
  assert.equal((await call('POST', `/orders/${o.id}/payments`, { amount: 10 }, admin)).status, 400);
  assert.equal((await call('POST', `/orders/${o.id}/payments`, { amount: 90, payment_date: '2999-01-01' }, admin)).status, 400);
  const pay = await call('POST', `/orders/${o.id}/payments`, { amount: 90 }, admin);
  assert.equal(pay.status, 201);
  assert.match(pay.body.receipt_no, /^OR-\d{4}-\d{5}$/);
  assert.equal((await call('POST', `/orders/${o.id}/payments`, { amount: 90 }, admin)).status, 409);

  const done = await move(o.id, 'Completed');
  assert.equal(done.status, 200);
  assert.ok(done.body.pickup_date);
  const h = (await call('GET', `/orders/${o.id}/history`, null, maria)).body.data;
  assert.deepEqual(h.map((x) => x.status), ['Received', 'Washing', 'Drying', 'Folding', 'Ready for Pickup', 'Completed']);
  assert.equal(h[1].updated_by, 'Shop Admin');

  const receipt = await call('GET', `/payments/${pay.body.id}/receipt`, null, maria);
  for (const k of ['receipt_no', 'order_no', 'customer', 'items', 'total', 'amount_paid', 'method', 'date']) assert.ok(receipt.body[k], k);
  const ana = await login('ana@example.com', 'password1');
  assert.equal((await call('GET', `/payments/${pay.body.id}/receipt`, null, ana)).status, 403);

  const found = (await call('GET', `/payments?search=${pay.body.receipt_no}`, null, admin)).body;
  assert.deepEqual([found.data.length, found.sales.count, found.sales.total], [1, 1, 90]);
  assert.equal((await call('PATCH', `/payments/${pay.body.id}`, { status: 'Unpaid', reason: 'x' }, admin)).status, 409);
});

test('payment status changes need a reason and follow the order', async () => {
  const o = await newOrder(admin, { customer_id: 1 });
  const p = (await call('POST', `/orders/${o.id}/payments`, { amount: 90 }, admin)).body;
  assert.equal((await call('PATCH', `/payments/${p.id}`, { status: 'Unpaid' }, admin)).status, 400);
  assert.equal((await call('PATCH', `/payments/${p.id}`, { status: 'Unpaid', reason: 'Wrong order' }, admin)).status, 200);
  assert.equal((await call('GET', `/orders/${o.id}`, null, admin)).body.payment_status, 'Unpaid');
  assert.equal((await call('GET', `/payments/${p.id}/receipt`, null, admin)).status, 409);
  assert.equal((await call('POST', `/orders/${o.id}/payments`, { amount: 90 }, admin)).status, 201);
  assert.equal((await call('PATCH', `/payments/${p.id}`, { status: 'Paid', reason: 'x' }, admin)).status, 409);
});

test('FR-16, FR-20: cancel needs a reason; only a staff cancel sends an SMS', async () => {
  sent.length = 0;
  const a = await newOrder(maria);
  assert.equal((await move(a.id, 'Cancelled', maria)).status, 400);
  assert.equal((await move(a.id, 'Cancelled', maria, 'Changed my mind')).body.sms, 'not_applicable');
  assert.equal(sent.length, 0);
  const b = await newOrder(maria);
  assert.equal((await move(b.id, 'Cancelled', admin, 'Machine broken')).body.sms, 'sent');
  const h = (await call('GET', `/orders/${b.id}/history`, null, maria)).body.data;
  assert.equal(h.at(-1).remarks, 'Machine broken');
});

test('NFR-09: a failed SMS keeps the status and is retried 3 times, 5 minutes apart', async () => {
  const o = await newOrder(admin, { customer_id: 1 });
  for (const s of ['Washing', 'Drying', 'Folding']) await move(o.id, s);
  smsMode = 'down';
  const r = await move(o.id, 'Ready for Pickup');
  assert.deepEqual([r.status, r.body.status, r.body.sms], [200, 'Ready for Pickup', 'pending']);
  const log = async () => (await pool.query('SELECT status, retry_count FROM sms_logs WHERE order_id = ?', [o.id]))[0][0];
  await sms.retryPending(); // too early: nothing happens
  assert.deepEqual({ ...(await log()) }, { status: 'pending', retry_count: 0 });
  for (let i = 1; i <= 3; i++) {
    await pool.query('UPDATE sms_logs SET last_attempt_at = NOW() - INTERVAL 5 MINUTE WHERE order_id = ?', [o.id]);
    await sms.retryPending();
    assert.deepEqual({ ...(await log()) }, { status: i === 3 ? 'failed' : 'pending', retry_count: i });
  }
  smsMode = 'ok';
});

test('FR-06: soft delete is blocked by active orders and closes the account', async () => {
  assert.equal((await call('DELETE', '/customers/1', null, admin)).status, 409);
  const ana = await login('ana@example.com', 'password1');
  const id = (await call('GET', '/customers?search=Ana', null, admin)).body.data[0].id;
  assert.equal((await call('DELETE', `/customers/${id}`, null, admin)).status, 200);
  assert.equal((await call('GET', '/orders', null, ana)).status, 401);
  const [[c]] = await pool.query('SELECT is_active FROM customers WHERE customer_id = ?', [id]);
  assert.equal(c.is_active, false);
});

test('FR-07, FR-17: search customers and orders', async () => {
  assert.equal((await call('GET', '/customers?search=0917000000', null, admin)).body.data.length, 2);
  const d = new Date();
  const today = `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
  const year = d.getFullYear();
  assert.equal((await call('GET', `/orders?search=LO-${year}-00001`, null, admin)).body.data.length, 1);
  assert.ok((await call('GET', `/orders?status=Received&search=maria&date=${today}`, null, admin)).body.data.length > 0);
  assert.equal((await call('GET', '/orders?date=2000-01-01', null, admin)).body.data.length, 0);
  assert.equal((await call('GET', '/orders?date=2026-02-31', null, admin)).status, 400);
});

test('FR-27 to FR-31: inventory', async () => {
  const i = (await call('POST', '/inventory-items', { name: 'Bleach', unit: 'bottles', quantity: 10, reorder_level: 5 }, admin)).body;
  assert.equal(i.low_stock, false);
  assert.equal((await call('POST', `/inventory-items/${i.id}/usages`, { quantity: 11 }, admin)).status, 400);
  const u = (await call('POST', `/inventory-items/${i.id}/usages`, { quantity: 5 }, admin)).body;
  assert.deepEqual([u.quantity, u.low_stock], [5, true]);
  assert.ok((await call('GET', '/inventory-items?lowStock=true', null, admin)).body.data.some((x) => x.id === i.id));
  assert.equal((await call('PATCH', `/inventory-items/${i.id}`, { quantity: 20 }, admin)).body.low_stock, false);
});

test('staff accounts: create, log in, reset, deactivate', async () => {
  const r = await call('POST', '/users/staff', { full_name: 'Staff One', email: 'staff@example.com', password: 'password1' }, admin);
  assert.equal(r.status, 201);
  const staff = await login('staff@example.com', 'password1');
  assert.equal((await call('GET', '/customers', null, staff)).status, 200);
  assert.equal((await call('PATCH', `/users/${r.body.id}`, { is_active: false }, staff)).status, 409);
  await call('PATCH', `/users/${r.body.id}`, { new_password: 'password2' }, admin);
  assert.ok(await login('staff@example.com', 'password2'));
  await call('PATCH', `/users/${r.body.id}`, { is_active: false }, admin);
  assert.equal((await call('GET', '/customers', null, staff)).status, 401);
});

test('order numbers stay unique when many orders arrive together', async () => {
  const made = await Promise.all(Array.from({ length: 30 }, (_, i) => newOrder(admin, { customer_id: 1 + (i % 2) })));
  assert.equal(new Set(made.map((o) => o.order_no)).size, 30, JSON.stringify(made.find((o) => o.error) || ''));
});

test('NFR-01, NFR-11: 30 users at once with 500 orders answer within 3 seconds', async () => {
  const rows = Array.from({ length: 500 }, (_, i) => [`LX-${i}`, 1, 1, 45]);
  await pool.query('INSERT INTO orders (order_no, customer_id, created_by, total_amount) VALUES ?', [rows]);
  const times = await Promise.all(Array.from({ length: 30 }, async () => {
    const t = Date.now();
    assert.equal((await call('GET', '/orders?limit=200', null, admin)).status, 200);
    return Date.now() - t;
  }));
  assert.ok(Math.max(...times) < 3000, `slowest: ${Math.max(...times)} ms`);
});
