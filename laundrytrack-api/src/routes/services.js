const router = require('express').Router();
const { pool } = require('../config/db');
const { requireStaff } = require('../middleware/auth');
const { E } = require('../utils/errors');
const v = require('../utils/validate');

const UNITS = ['kg', 'piece'];
const SELECT = 'SELECT service_id AS id, name, unit, price, is_active FROM services';

async function getService(id) {
  const [rows] = await pool.query(`${SELECT} WHERE service_id = ? AND is_active = 1`, [id]);
  if (!rows.length) throw E.notFound('Service not found');
  return rows[0];
}

// FR-09
router.get('/', async (req, res) => {
  const [rows] = await pool.query(`${SELECT} WHERE is_active = 1 ORDER BY name`);
  res.json({ data: rows });
});

// FR-08
router.post('/', requireStaff, async (req, res) => {
  const b = req.body || {};
  const [r] = await pool.query('INSERT INTO services (name, unit, price) VALUES (?,?,?)', [
    v.reqString(b.name, 'name', 100),
    v.oneOf(b.unit, UNITS, 'unit'),
    v.posNumber(b.price, 'price'),
  ]);
  res.status(201).json(await getService(r.insertId));
});

// FR-10: existing orders keep the price saved in order_items
router.patch('/:id', requireStaff, async (req, res) => {
  const id = v.id(req.params.id);
  const b = req.body || {};
  const set = {};
  if (b.name !== undefined) set.name = v.reqString(b.name, 'name', 100);
  if (b.unit !== undefined) set.unit = v.oneOf(b.unit, UNITS, 'unit');
  if (b.price !== undefined) set.price = v.posNumber(b.price, 'price');
  if (!Object.keys(set).length) throw E.badRequest('Nothing to update');
  await getService(id);
  await pool.query('UPDATE services SET ? WHERE service_id = ?', [set, id]);
  res.json(await getService(id));
});

// FR-11
router.delete('/:id', requireStaff, async (req, res) => {
  const id = v.id(req.params.id);
  await getService(id);
  await pool.query('UPDATE services SET is_active = 0 WHERE service_id = ?', [id]);
  res.json({ message: 'Service deactivated' });
});

module.exports = router;
