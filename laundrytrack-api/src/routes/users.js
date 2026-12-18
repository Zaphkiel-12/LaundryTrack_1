const router = require('express').Router();
const bcrypt = require('bcryptjs');
const config = require('../config');
const { pool } = require('../config/db');
const { requireStaff } = require('../middleware/auth');
const { E } = require('../utils/errors');
const v = require('../utils/validate');

router.use(requireStaff);

router.get('/staff', async (req, res) => {
  const [rows] = await pool.query(
    "SELECT user_id AS id, full_name, email, is_active, created_at FROM users WHERE role = 'admin_staff' ORDER BY full_name"
  );
  res.json({ data: rows });
});

router.post('/staff', async (req, res) => {
  const b = req.body || {};
  const email = v.email(b.email);
  const fullName = v.reqString(b.full_name, 'full_name', 120);
  const hash = await bcrypt.hash(v.password(b.password), config.bcryptCost);
  const [dup] = await pool.query('SELECT user_id FROM users WHERE email = ?', [email]);
  if (dup.length) throw E.conflict('Email is already registered');
  const [r] = await pool.query(
    "INSERT INTO users (full_name, email, password_hash, role) VALUES (?,?,?,'admin_staff')",
    [fullName, email, hash]
  );
  res.status(201).json({ id: r.insertId, email, full_name: fullName, role: 'admin_staff', is_active: true });
});

router.patch('/:id', async (req, res) => {
  const id = v.id(req.params.id);
  const b = req.body || {};
  const [rows] = await pool.query('SELECT role FROM users WHERE user_id = ?', [id]);
  if (!rows.length) throw E.notFound('User not found');
  if (rows[0].role !== 'admin_staff') throw E.badRequest('Only staff accounts can be changed here');

  const set = {};
  if (b.is_active !== undefined) {
    if (typeof b.is_active !== 'boolean') throw E.badRequest('is_active must be true or false');
    if (!b.is_active && id === req.user.id) throw E.conflict('You cannot deactivate your own account');
    set.is_active = b.is_active;
  }
  if (b.new_password !== undefined) set.password_hash = await bcrypt.hash(v.password(b.new_password), config.bcryptCost);
  if (!Object.keys(set).length) throw E.badRequest('Provide is_active and/or new_password');
  await pool.query('UPDATE users SET ? WHERE user_id = ?', [set, id]);
  res.json({ message: 'Staff account updated' });
});

module.exports = router;
