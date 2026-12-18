const router = require('express').Router();
const { pool, withTx } = require('../config/db');
const { requireStaff, isStaff } = require('../middleware/auth');
const { E } = require('../utils/errors');
const v = require('../utils/validate');

const FROM = `FROM payments p
  JOIN orders o ON o.order_id = p.order_id
  JOIN customers c ON c.customer_id = o.customer_id`;

// FR-24, FR-26 and the sales report. `sales` counts Paid payments only and follows the same filters.
router.get('/', async (req, res) => {
  const { limit, offset } = v.limitOffset(req.query);
  const where = ['1 = 1'];
  const params = [];
  if (!isStaff(req.user)) {
    where.push('o.customer_id = ?');
    params.push(req.user.customerId || 0);
  }
  if (req.query.search) {
    where.push('(p.receipt_no LIKE ? OR o.order_no LIKE ? OR c.full_name LIKE ?)');
    const search = `%${req.query.search}%`;
    params.push(search, search, search);
  }
  if (req.query.from) {
    where.push('p.paid_at >= ?');
    params.push(v.date(req.query.from, 'from'));
  }
  if (req.query.to) {
    where.push('p.paid_at < DATE_ADD(?, INTERVAL 1 DAY)');
    params.push(v.date(req.query.to, 'to'));
  }
  const filter = `WHERE ${where.join(' AND ')}`;
  const [rows] = await pool.query(
    `SELECT p.payment_id AS id, p.receipt_no, p.order_id, o.order_no, c.full_name AS customer_name,
            p.amount, p.method, p.paid_at AS payment_date, p.status
       ${FROM} ${filter} ORDER BY p.payment_id DESC LIMIT ? OFFSET ?`,
    [...params, limit, offset]
  );
  const [[sales]] = await pool.query(
    `SELECT COUNT(*) AS count, COALESCE(SUM(p.amount), 0) AS total ${FROM} ${filter} AND p.status = 'Paid'`,
    params
  );
  res.json({ data: rows, limit, offset, sales });
});

router.patch('/:id', requireStaff, async (req, res) => {
  const id = v.id(req.params.id);
  const body = req.body || {};
  const status = v.oneOf(body.status, ['Paid', 'Unpaid'], 'status');
  const reason = v.reqString(body.reason, 'reason');
  await withTx(async (conn) => {
    const [found] = await conn.query('SELECT order_id FROM payments WHERE payment_id = ?', [id]);
    if (!found.length) throw E.notFound('Payment not found');
    // Lock the order first, the same way as recording a payment does.
    const [[order]] = await conn.query('SELECT * FROM orders WHERE order_id = ? FOR UPDATE', [found[0].order_id]);
    const [[payment]] = await conn.query('SELECT * FROM payments WHERE payment_id = ? FOR UPDATE', [id]);
    if (payment.status === status) throw E.conflict(`This payment is already ${status}`);
    if (status === 'Unpaid' && order.status === 'Completed') throw E.conflict('A completed order must stay Paid');
    if (status === 'Paid') {
      if (order.status === 'Cancelled') throw E.conflict('A cancelled order cannot be paid');
      if (order.payment_status === 'Paid') throw E.conflict('This order already has another payment');
      if (v.toCents(payment.amount) !== v.toCents(order.total_amount)) {
        throw E.conflict('The order total has changed. Record a new payment instead');
      }
    }
    await conn.query('UPDATE payments SET status = ?, status_reason = ? WHERE payment_id = ?', [status, reason, id]);
    await conn.query('UPDATE orders SET payment_status = ? WHERE order_id = ?', [status, order.order_id]);
  });
  const [rows] = await pool.query(
    `SELECT payment_id AS id, receipt_no, order_id, amount, method, paid_at AS payment_date, status, status_reason
       FROM payments WHERE payment_id = ?`,
    [id]
  );
  res.json(rows[0]);
});

// FR-25
router.get('/:id/receipt', async (req, res) => {
  const id = v.id(req.params.id);
  const [rows] = await pool.query(
    `SELECT p.*, o.order_no, o.total_amount, o.customer_id, c.full_name AS customer_name ${FROM} WHERE p.payment_id = ?`,
    [id]
  );
  if (!rows.length) throw E.notFound('Payment not found');
  const p = rows[0];
  if (!isStaff(req.user) && p.customer_id !== req.user.customerId) {
    throw E.forbidden('You can only access your own receipts'); // NFR-05
  }
  if (p.status !== 'Paid') throw E.conflict('This payment is marked Unpaid, so it has no valid receipt');
  const [items] = await pool.query(
    `SELECT s.name AS service_name, s.unit, i.quantity, i.unit_price, i.subtotal
       FROM order_items i JOIN services s ON s.service_id = i.service_id
      WHERE i.order_id = ? ORDER BY i.item_id`,
    [p.order_id]
  );
  res.json({
    receipt_no: p.receipt_no,
    order_no: p.order_no,
    customer: p.customer_name,
    items,
    total: p.total_amount,
    amount_paid: p.amount,
    method: p.method,
    date: p.paid_at,
    status: p.status,
  });
});

module.exports = router;
