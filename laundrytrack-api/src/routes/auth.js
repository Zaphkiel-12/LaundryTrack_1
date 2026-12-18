const router = require('express').Router();
const bcrypt = require('bcryptjs');
const jwt = require('jsonwebtoken');
const config = require('../config');
const { pool, withTx } = require('../config/db');
const { E } = require('../utils/errors');
const v = require('../utils/validate');

// FR-01
router.post('/register', async (req, res) => {
  const b = req.body || {};
  const fullName = v.reqString(b.full_name, 'full_name', 120);
  const email = v.email(b.email);
  const password = v.password(b.password);
  const mobile = v.optMobile(b.mobile_number);
  const address = v.optString(b.address, 'address', 255);
  if (b.consent !== true) throw E.badRequest('Consent to data processing is required (RA 10173)');

  const hash = await bcrypt.hash(password, config.bcryptCost);
  const ids = await withTx(async (conn) => {
    const [dup] = await conn.query('SELECT user_id FROM users WHERE email = ?', [email]);
    if (dup.length) throw E.conflict('Email is already registered');
    const [u] = await conn.query(
      "INSERT INTO users (full_name, email, mobile_no, password_hash, role) VALUES (?,?,?,?,'customer')",
      [fullName, email, mobile, hash]
    );
    const [c] = await conn.query(
      'INSERT INTO customers (user_id, full_name, mobile_no, address, consent_at) VALUES (?,?,?,?,NOW())',
      [u.insertId, fullName, mobile, address]
    );
    return { user_id: u.insertId, customer_id: c.insertId };
  });
  res.status(201).json({ ...ids, email, full_name: fullName, role: 'customer' });
});

// FR-02
router.post('/login', async (req, res) => {
  const b = req.body || {};
  // The desktop app accepts the short default admin username as well as email.
  const suppliedLogin = typeof b.email === 'string' ? b.email.trim() : '';
  const email = suppliedLogin.toLowerCase() === 'admin'
    ? (process.env.ADMIN_EMAIL || 'admin@laundrytrack.local').toLowerCase()
    : v.email(suppliedLogin);
  if (typeof b.password !== 'string' || !b.password) throw E.badRequest('password is required');

  const [rows] = await pool.query(
    `SELECT u.user_id, u.email, u.password_hash, u.full_name, u.role, u.is_active, c.customer_id
       FROM users u LEFT JOIN customers c ON c.user_id = u.user_id
      WHERE u.email = ?`,
    [email]
  );
  const u = rows[0];
  const ok = u && u.is_active && (await bcrypt.compare(b.password, u.password_hash));
  if (!ok) throw E.unauthorized('Wrong email or password');

  const token = jwt.sign({ sub: u.user_id, role: u.role }, config.jwtSecret, { expiresIn: config.jwtExpiresIn });
  res.json({
    token,
    expires_in: config.jwtExpiresIn,
    user: { id: u.user_id, email: u.email, full_name: u.full_name, role: u.role, customer_id: u.customer_id },
  });
});

module.exports = router;
