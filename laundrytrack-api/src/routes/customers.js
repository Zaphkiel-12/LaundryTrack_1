const router = require('express').Router();
const { pool, withTx } = require('../config/db');
const { requireStaff, isStaff } = require('../middleware/auth');
const { E } = require('../utils/errors');
const v = require('../utils/validate');

const SELECT = `SELECT c.customer_id AS id, c.user_id, c.full_name, u.email, c.mobile_no AS mobile_number,
    c.address, c.is_active, c.created_at
  FROM customers c LEFT JOIN users u ON u.user_id = c.user_id`;

async function getCustomer(id) {
  const [rows] = await pool.query(`${SELECT} WHERE c.customer_id = ?`, [id]);
  if (!rows.length) throw E.notFound('Customer not found');
  return rows[0];
}

async function updateCustomer(id, b) {
  const set = {};
  if (b.full_name !== undefined) set.full_name = v.reqString(b.full_name, 'full_name', 120);
  if (b.mobile_number !== undefined) set.mobile_no = v.mobile(b.mobile_number);
  if (b.address !== undefined) set.address = v.optString(b.address, 'address', 255);
  if (!Object.keys(set).length) throw E.badRequest('Nothing to update');
  await withTx(async (conn) => {
    const [rows] = await conn.query(
      'SELECT user_id FROM customers WHERE customer_id = ? AND is_active = 1 FOR UPDATE', [id]);
    if (!rows.length) throw E.notFound('Customer not found');
    await conn.query('UPDATE customers SET ? WHERE customer_id = ?', [set, id]);
    // Keep the linked login account in step with the profile.
    const { address, ...account } = set;
    if (rows[0].user_id && Object.keys(account).length) {
      await conn.query('UPDATE users SET ? WHERE user_id = ?', [account, rows[0].user_id]);
    }
  });
  return getCustomer(id);
}

// FR-05: a customer edits their own profile. They read it with GET /customers/{own id}.
router.patch('/me', async (req, res) => {
  if (!req.user.customerId) throw E.notFound('No customer profile for this account');
  res.json(await updateCustomer(req.user.customerId, req.body || {}));
});

// FR-04, FR-07
router.get('/', requireStaff, async (req, res) => {
  const { limit, offset } = v.limitOffset(req.query);
  const where = ['c.is_active = 1'];
  const params = [];
  if (req.query.search) {
    where.push('(c.full_name LIKE ? OR c.mobile_no LIKE ?)');
    params.push(`%${req.query.search}%`, `%${req.query.search}%`);
  }
  const [rows] = await pool.query(
    `${SELECT} WHERE ${where.join(' AND ')} ORDER BY c.full_name, c.customer_id LIMIT ? OFFSET ?`,
    [...params, limit, offset]
  );
  res.json({ data: rows, limit, offset });
});

// FR-03
router.post('/', requireStaff, async (req, res) => {
  const b = req.body || {};
  const [r] = await pool.query('INSERT INTO customers (full_name, mobile_no, address) VALUES (?,?,?)', [
    v.reqString(b.full_name, 'full_name', 120),
    v.mobile(b.mobile_number),
    v.optString(b.address, 'address', 255),
  ]);
  res.status(201).json(await getCustomer(r.insertId));
});

// FR-04
router.get('/:id', async (req, res) => {
  const id = v.id(req.params.id);
  if (!isStaff(req.user) && req.user.customerId !== id) throw E.forbidden(); // NFR-05
  const customer = await getCustomer(id);
  const [orders] = await pool.query(
    `SELECT order_id AS id, order_no, status, payment_status, total_amount, created_at
       FROM orders WHERE customer_id = ? ORDER BY order_id DESC`,
    [id]
  );
  res.json({ ...customer, orders });
});

// FR-05
router.patch('/:id', requireStaff, async (req, res) => {
  res.json(await updateCustomer(v.id(req.params.id), req.body || {}));
});

// FR-06
router.delete('/:id', requireStaff, async (req, res) => {
  const id = v.id(req.params.id);
  await withTx(async (conn) => {
    const [rows] = await conn.query(
      'SELECT user_id FROM customers WHERE customer_id = ? AND is_active = 1 FOR UPDATE', [id]);
    if (!rows.length) throw E.notFound('Customer not found');
    const [[{ n }]] = await conn.query(
      "SELECT COUNT(*) AS n FROM orders WHERE customer_id = ? AND status NOT IN ('Completed','Cancelled')", [id]);
    if (n > 0) throw E.conflict('This customer has an active order and cannot be deleted');
    await conn.query('UPDATE customers SET is_active = 0 WHERE customer_id = ?', [id]);
    if (rows[0].user_id) await conn.query('UPDATE users SET is_active = 0 WHERE user_id = ?', [rows[0].user_id]);
  });
  res.json({ message: 'Customer deactivated' });
});

module.exports = router;
