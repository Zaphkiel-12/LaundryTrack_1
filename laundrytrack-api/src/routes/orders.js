const router = require('express').Router();
const { pool, withTx } = require('../config/db');
const { requireStaff, isStaff } = require('../middleware/auth');
const { E } = require('../utils/errors');
const v = require('../utils/validate');
const { nextNumber } = require('../utils/numbers');
const { notify } = require('../utils/sms');

const ORDER_PREFIX = 'LO';   // SRS 1.4 and 7.2 (FR-13 says LT)
const RECEIPT_PREFIX = 'OR'; // SRS 1.4
const FLOW = ['Received', 'Washing', 'Drying', 'Folding', 'Ready for Pickup', 'Completed'];
const STATUSES = [...FLOW, 'Cancelled'];

async function loadOrder(conn, id, lock = false) {
  const [rows] = await conn.query(
    `SELECT o.*, c.full_name AS customer_name, c.mobile_no
       FROM orders o JOIN customers c ON c.customer_id = o.customer_id
      WHERE o.order_id = ? ${lock ? 'FOR UPDATE' : ''}`,
    [id]
  );
  if (!rows.length) throw E.notFound('Order not found');
  return rows[0];
}

function assertAccess(user, order) {
  if (!isStaff(user) && order.customer_id !== user.customerId) {
    throw E.forbidden('You can only access your own orders'); // NFR-05
  }
}

async function orderDetail(id) {
  const o = await loadOrder(pool, id);
  const [items] = await pool.query(
    `SELECT i.item_id AS id, i.service_id, s.name AS service_name, s.unit, i.quantity, i.unit_price, i.subtotal
       FROM order_items i JOIN services s ON s.service_id = i.service_id
      WHERE i.order_id = ? ORDER BY i.item_id`,
    [id]
  );
  const [payments] = await pool.query(
    `SELECT payment_id AS id, receipt_no, amount, method, paid_at AS payment_date, status
       FROM payments WHERE order_id = ? ORDER BY status = 'Paid' DESC, payment_id DESC LIMIT 1`,
    [id]
  );
  return {
    id: o.order_id,
    order_no: o.order_no,
    customer_id: o.customer_id,
    customer_name: o.customer_name,
    status: o.status,
    payment_status: o.payment_status,
    total_amount: o.total_amount,
    remarks: o.remarks,
    pickup_date: o.pickup_date,
    created_at: o.created_at,
    items,
    payment: payments[0] || null,
  };
}

/**
 * Checks the items and computes the total on the server (NFR-10).
 * When an order is edited, `existing` keeps the price of services that are already in it (FR-10).
 */
async function priceItems(conn, items, existing = new Map()) {
  if (!Array.isArray(items) || !items.length) throw E.badRequest('items must be a non-empty array');
  if (items.length > 50) throw E.badRequest('An order can have at most 50 line items');
  const wanted = new Map();
  for (const it of items) {
    const sid = v.id(it?.service_id, 'service_id');
    if (wanted.has(sid)) throw E.badRequest('Each service can appear only once per order');
    wanted.set(sid, v.posNumber(it.quantity, 'quantity'));
  }
  const [services] = await conn.query(
    'SELECT service_id, name, unit, price, is_active FROM services WHERE service_id IN (?)',
    [[...wanted.keys()]]
  );
  const byId = new Map(services.map((s) => [s.service_id, s]));
  let total = 0;
  const rows = [...wanted].map(([sid, quantity]) => {
    const s = byId.get(sid);
    if (!s || (!s.is_active && !existing.has(sid))) throw E.badRequest(`Service ${sid} not found or inactive`);
    if (s.unit === 'piece' && !Number.isInteger(quantity)) {
      throw E.badRequest(`Quantity for "${s.name}" must be a whole number`);
    }
    const unitPrice = existing.get(sid) ?? s.price;
    const cents = Math.round((v.toCents(unitPrice) * v.toCents(quantity)) / 100);
    total += cents;
    return [sid, quantity, unitPrice, cents / 100];
  });
  if (total > 9999999999) throw E.badRequest('The order total is too large');
  return { rows, total: total / 100 };
}

const insertItems = (conn, orderId, rows) =>
  conn.query('INSERT INTO order_items (order_id, service_id, quantity, unit_price, subtotal) VALUES ?', [
    rows.map((r) => [orderId, ...r]),
  ]);

const insertHistory = (conn, orderId, status, remarks, userId) =>
  conn.query('INSERT INTO order_status_history (order_id, status, remarks, updated_by) VALUES (?,?,?,?)', [
    orderId, status, remarks, userId,
  ]);

// FR-14, FR-17
router.get('/', async (req, res) => {
  const { limit, offset } = v.limitOffset(req.query);
  const where = ['1 = 1'];
  const params = [];
  if (!isStaff(req.user)) {
    where.push('o.customer_id = ?');
    params.push(req.user.customerId || 0);
  }
  if (req.query.status) {
    where.push('o.status = ?');
    params.push(v.oneOf(req.query.status, STATUSES, 'status'));
  }
  if (req.query.search) {
    where.push('(o.order_no LIKE ? OR c.full_name LIKE ?)');
    params.push(`%${req.query.search}%`, `%${req.query.search}%`);
  }
  if (req.query.date) {
    where.push('DATE(o.created_at) = ?');
    params.push(v.date(req.query.date, 'date'));
  }
  const [rows] = await pool.query(
    `SELECT o.order_id AS id, o.order_no, o.status, o.payment_status, o.total_amount, o.created_at,
            o.customer_id, c.full_name AS customer_name,
            (SELECT GROUP_CONCAT(s.name ORDER BY i.item_id SEPARATOR ', ')
               FROM order_items i JOIN services s ON s.service_id = i.service_id
              WHERE i.order_id = o.order_id) AS services
       FROM orders o JOIN customers c ON c.customer_id = o.customer_id
      WHERE ${where.join(' AND ')}
      ORDER BY o.order_id DESC LIMIT ? OFFSET ?`,
    [...params, limit, offset]
  );
  res.json({ data: rows, limit, offset });
});

// FR-12, FR-13
router.post('/', async (req, res) => {
  const body = req.body || {};
  const customerId = isStaff(req.user) ? v.id(body.customer_id, 'customer_id') : req.user.customerId;
  if (!customerId) throw E.forbidden('No customer profile for this account');
  const remarks = v.optString(body.remarks, 'remarks', 255);

  const id = await withTx(async (conn) => {
    const [customer] = await conn.query(
      'SELECT customer_id FROM customers WHERE customer_id = ? AND is_active = 1 FOR UPDATE', [customerId]);
    if (!customer.length) throw E.badRequest('Customer not found or inactive');
    const { rows, total } = await priceItems(conn, body.items);
    const orderNo = await nextNumber(conn, 'orders', 'order_no', ORDER_PREFIX);
    const [o] = await conn.query(
      'INSERT INTO orders (order_no, customer_id, created_by, total_amount, remarks) VALUES (?,?,?,?,?)',
      [orderNo, customerId, req.user.id, total, remarks]
    );
    await insertItems(conn, o.insertId, rows);
    await insertHistory(conn, o.insertId, 'Received', null, req.user.id);
    return o.insertId;
  });
  res.status(201).json(await orderDetail(id));
});

// FR-14
router.get('/:id', async (req, res) => {
  const id = v.id(req.params.id);
  assertAccess(req.user, await loadOrder(pool, id));
  res.json(await orderDetail(id));
});

// FR-15
router.patch('/:id', requireStaff, async (req, res) => {
  const id = v.id(req.params.id);
  const body = req.body || {};
  if (body.items === undefined && body.remarks === undefined) throw E.badRequest('Provide items and/or remarks');
  await withTx(async (conn) => {
    const order = await loadOrder(conn, id, true);
    if (order.status !== 'Received') throw E.conflict('Only orders that are still Received can be edited');
    if (body.items !== undefined) {
      if (order.payment_status === 'Paid') throw E.conflict('This order is already paid, so its items cannot change');
      const [old] = await conn.query('SELECT service_id, unit_price FROM order_items WHERE order_id = ?', [id]);
      const { rows, total } = await priceItems(conn, body.items, new Map(old.map((i) => [i.service_id, i.unit_price])));
      await conn.query('DELETE FROM order_items WHERE order_id = ?', [id]);
      await insertItems(conn, id, rows);
      await conn.query('UPDATE orders SET total_amount = ? WHERE order_id = ?', [total, id]);
    }
    if (body.remarks !== undefined) {
      await conn.query('UPDATE orders SET remarks = ? WHERE order_id = ?', [v.optString(body.remarks, 'remarks', 255), id]);
    }
  });
  res.json(await orderDetail(id));
});

// FR-16, FR-18, FR-19, FR-20
router.patch('/:id/status', async (req, res) => {
  const id = v.id(req.params.id);
  const body = req.body || {};
  const next = v.oneOf(body.status, STATUSES, 'status');
  const note = v.optString(body.reason ?? body.remarks, 'reason', 255);
  const staff = isStaff(req.user);

  const order = await withTx(async (conn) => {
    const current = await loadOrder(conn, id, true);
    assertAccess(req.user, current);
    if (next === 'Cancelled') {
      if (current.status !== 'Received') throw E.conflict('Only orders that are still Received can be cancelled');
      if (current.payment_status === 'Paid') throw E.conflict('Mark the payment as Unpaid before cancelling a paid order');
      if (!note) throw E.badRequest('A reason is required to cancel an order');
    } else {
      if (!staff) throw E.forbidden('Customers can only cancel their own order');
      const i = FLOW.indexOf(current.status);
      if (i < 0 || FLOW[i + 1] !== next) throw E.conflict(`Invalid status step: ${current.status} to ${next}`);
      if (next === 'Completed' && current.payment_status !== 'Paid') {
        throw E.conflict('The order must be Paid before it can be Completed'); // SRS Figure 2
      }
    }
    await conn.query(
      `UPDATE orders SET status = ?${next === 'Completed' ? ', pickup_date = NOW()' : ''} WHERE order_id = ?`,
      [next, id]
    );
    await insertHistory(conn, id, next, note, req.user.id);
    return current;
  });

  // The status is already saved, so an SMS problem can never undo it (NFR-02, NFR-09).
  let sms = 'not_applicable';
  const text = next === 'Ready for Pickup' ? 'is ready for pickup.'
    : next === 'Cancelled' && staff ? 'has been cancelled by the shop.' : null;
  if (text) {
    sms = await notify({
      orderId: id,
      mobile: order.mobile_no,
      message: `Hi ${order.customer_name.split(' ')[0]}, your laundry order ${order.order_no} ${text}`,
    });
  }
  res.json({ ...(await orderDetail(id)), sms });
});

// FR-19, FR-21
router.get('/:id/history', async (req, res) => {
  const id = v.id(req.params.id);
  assertAccess(req.user, await loadOrder(pool, id));
  const [rows] = await pool.query(
    `SELECT h.history_id AS id, h.status, h.remarks, h.changed_at, u.full_name AS updated_by
       FROM order_status_history h JOIN users u ON u.user_id = h.updated_by
      WHERE h.order_id = ? ORDER BY h.history_id`,
    [id]
  );
  res.json({ data: rows });
});

// FR-22, NFR-06
router.post('/:id/payments', requireStaff, async (req, res) => {
  const id = v.id(req.params.id);
  const body = req.body || {};
  const amount = v.posNumber(body.amount, 'amount');
  const paidAt = v.pastDate(body.payment_date, 'payment_date');

  const paymentId = await withTx(async (conn) => {
    const order = await loadOrder(conn, id, true);
    if (order.status === 'Cancelled') throw E.conflict('A cancelled order cannot be paid');
    if (order.payment_status === 'Paid') throw E.conflict('This order is already paid');
    if (v.toCents(amount) !== v.toCents(order.total_amount)) {
      throw E.badRequest(`The amount must equal the order total (${order.total_amount.toFixed(2)})`);
    }
    const receiptNo = await nextNumber(conn, 'payments', 'receipt_no', RECEIPT_PREFIX);
    const [p] = await conn.query(
      "INSERT INTO payments (receipt_no, order_id, amount, status, recorded_by, paid_at) VALUES (?,?,?,'Paid',?,?)",
      [receiptNo, id, amount, req.user.id, paidAt]
    );
    await conn.query("UPDATE orders SET payment_status = 'Paid' WHERE order_id = ?", [id]);
    return p.insertId;
  });
  const [rows] = await pool.query(
    `SELECT payment_id AS id, receipt_no, order_id, amount, method, paid_at AS payment_date, status
       FROM payments WHERE payment_id = ?`,
    [paymentId]
  );
  res.status(201).json(rows[0]);
});

module.exports = router;
