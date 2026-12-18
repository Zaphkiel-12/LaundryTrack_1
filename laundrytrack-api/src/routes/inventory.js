const router = require('express').Router();
const { pool, withTx } = require('../config/db');
const { requireStaff } = require('../middleware/auth');
const { E } = require('../utils/errors');
const v = require('../utils/validate');

router.use(requireStaff);

const SELECT = `SELECT item_id AS id, name, unit, stock_qty AS quantity, reorder_level,
  stock_qty <= reorder_level AS low_stock, updated_at FROM inventory_items`;
const out = (r) => ({ ...r, low_stock: Boolean(r.low_stock) }); // FR-31

async function getItem(conn, id) {
  const [rows] = await conn.query(`${SELECT} WHERE item_id = ?`, [id]);
  return out(rows[0]);
}
async function lockItem(conn, id) {
  const [rows] = await conn.query('SELECT * FROM inventory_items WHERE item_id = ? FOR UPDATE', [id]);
  if (!rows.length) throw E.notFound('Inventory item not found');
  return rows[0];
}

// FR-28, FR-31
router.get('/', async (req, res) => {
  const low = req.query.lowStock === 'true' ? 'WHERE stock_qty <= reorder_level' : '';
  const [rows] = await pool.query(`${SELECT} ${low} ORDER BY name`);
  res.json({ data: rows.map(out) });
});

// FR-27
router.post('/', async (req, res) => {
  const b = req.body || {};
  const [r] = await pool.query(
    'INSERT INTO inventory_items (name, unit, stock_qty, reorder_level) VALUES (?,?,?,?)',
    [
      v.reqString(b.name, 'name', 100),
      v.reqString(b.unit, 'unit', 30),
      v.nonNegNumber(b.quantity ?? 0, 'quantity'),
      v.nonNegNumber(b.reorder_level ?? 0, 'reorder_level'),
    ]
  );
  res.status(201).json(await getItem(pool, r.insertId));
});

// FR-29
router.patch('/:id', async (req, res) => {
  const id = v.id(req.params.id);
  const b = req.body || {};
  const set = {};
  if (b.name !== undefined) set.name = v.reqString(b.name, 'name', 100);
  if (b.unit !== undefined) set.unit = v.reqString(b.unit, 'unit', 30);
  if (b.quantity !== undefined) set.stock_qty = v.nonNegNumber(b.quantity, 'quantity');
  if (b.reorder_level !== undefined) set.reorder_level = v.nonNegNumber(b.reorder_level, 'reorder_level');
  if (!Object.keys(set).length) throw E.badRequest('Nothing to update');
  const item = await withTx(async (conn) => {
    await lockItem(conn, id);
    await conn.query('UPDATE inventory_items SET ? WHERE item_id = ?', [set, id]);
    return getItem(conn, id);
  });
  res.json(item);
});

// FR-30
router.post('/:id/usages', async (req, res) => {
  const id = v.id(req.params.id);
  const b = req.body || {};
  const qty = v.posNumber(b.quantity, 'quantity');
  const usedAt = v.pastDate(b.usage_date, 'usage_date');
  const item = await withTx(async (conn) => {
    const row = await lockItem(conn, id);
    const left = v.toCents(row.stock_qty) - v.toCents(qty);
    if (left < 0) throw E.badRequest(`Usage is more than the stock on hand (${row.stock_qty} ${row.unit})`);
    await conn.query('UPDATE inventory_items SET stock_qty = ? WHERE item_id = ?', [left / 100, id]);
    await conn.query('INSERT INTO supply_usage (item_id, recorded_by, qty_used, used_at) VALUES (?,?,?,DATE(?))', [
      id, req.user.id, qty, usedAt,
    ]);
    return getItem(conn, id);
  });
  res.status(201).json(item);
});

module.exports = router;
