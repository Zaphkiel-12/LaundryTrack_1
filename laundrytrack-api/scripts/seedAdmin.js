// Creates or resets the default admin account from ADMIN_* values in .env.
const bcrypt = require('bcryptjs');
const config = require('../src/config');
const { pool } = require('../src/config/db');

(async () => {
  const email = (process.env.ADMIN_EMAIL || 'admin@laundrytrack.local').trim().toLowerCase();
  const password = process.env.ADMIN_PASSWORD || 'admin123';
  const name = process.env.ADMIN_NAME || 'admin';
  if (!email || !password) throw new Error('Set ADMIN_EMAIL and ADMIN_PASSWORD in .env');

  const hash = await bcrypt.hash(password, config.bcryptCost);
  const [existing] = await pool.query('SELECT user_id, role FROM users WHERE email = ?', [email]);

  if (existing.length) {
    if (existing[0].role !== 'admin_staff') {
      throw new Error('The configured admin email is already used by a non-admin account.');
    }
    await pool.query(
      'UPDATE users SET full_name = ?, password_hash = ?, is_active = 1 WHERE user_id = ?',
      [name, hash, existing[0].user_id]
    );
    console.log('Admin account updated:', email);
  } else {
    await pool.query(
      "INSERT INTO users (full_name, email, password_hash, role, is_active) VALUES (?,?,?,'admin_staff',1)",
      [name, email, hash]
    );
    console.log('Admin account created:', email);
  }
})()
  .catch((err) => {
    console.error(err.message);
    process.exitCode = 1;
  })
  .finally(() => pool.end());
