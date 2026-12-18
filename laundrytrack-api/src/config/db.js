const mysql = require('mysql2/promise');
const config = require('./index');

const pool = mysql.createPool({
  ...config.db,
  waitForConnections: true,
  connectionLimit: 10,
  dateStrings: ['DATE'], // a DATE stays 'YYYY-MM-DD'; DATETIME and TIMESTAMP become JS dates
  // DECIMAL -> number, TINYINT(1) -> boolean
  typeCast(field, next) {
    if (field.type === 'NEWDECIMAL') {
      const v = field.string();
      return v === null ? null : Number(v);
    }
    if (field.type === 'TINY' && field.length === 1) {
      const v = field.string();
      return v === null ? null : v === '1';
    }
    return next();
  },
});

/** Run fn(conn) inside a transaction. Retries on duplicate keys and deadlocks (two people saving at once). */
async function withTx(fn, retries = 10) {
  for (let attempt = 0; ; attempt++) {
    const conn = await pool.getConnection();
    try {
      await conn.beginTransaction();
      const result = await fn(conn);
      await conn.commit();
      return result;
    } catch (err) {
      await conn.rollback().catch(() => {});
      if (['ER_DUP_ENTRY', 'ER_LOCK_DEADLOCK'].includes(err.code) && attempt < retries) continue;
      throw err;
    } finally {
      conn.release();
    }
  }
}

module.exports = { pool, withTx };
