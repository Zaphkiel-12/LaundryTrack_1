const jwt = require('jsonwebtoken');
const config = require('../config');
const { pool } = require('../config/db');
const { E } = require('../utils/errors');

// Admin and Staff share one role, admin_staff (SRS 2.2 and the ERD).
const isStaff = (user) => user.role === 'admin_staff';

/** A JWT is required; role and active state are re-read from the database on every request (NFR-04). */
async function authenticate(req, res, next) {
  const [scheme, token] = (req.headers.authorization || '').split(' ');
  if (scheme !== 'Bearer' || !token) throw E.unauthorized();

  let payload;
  try {
    payload = jwt.verify(token, config.jwtSecret);
  } catch {
    throw E.unauthorized('Invalid or expired token');
  }

  const [rows] = await pool.query(
    `SELECT u.user_id, u.email, u.role, u.full_name, u.is_active, c.customer_id
       FROM users u LEFT JOIN customers c ON c.user_id = u.user_id
      WHERE u.user_id = ?`,
    [payload.sub]
  );
  const u = rows[0];
  if (!u || !u.is_active) throw E.unauthorized('Account not found or inactive');

  req.user = { id: u.user_id, email: u.email, role: u.role, fullName: u.full_name, customerId: u.customer_id };
  next();
}

const requireStaff = (req, res, next) => {
  if (!isStaff(req.user)) throw E.forbidden();
  next();
};

module.exports = { authenticate, requireStaff, isStaff };
