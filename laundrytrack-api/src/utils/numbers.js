/** Next sequential number like LO-2026-00001. Call inside a transaction. table/column/prefix are constants, never user input. */
async function nextNumber(conn, table, column, prefix) {
  const p = `${prefix}-${new Date().getFullYear()}-`;
  const [rows] = await conn.query(
    `SELECT ${column} AS v FROM ${table} WHERE ${column} LIKE ? ORDER BY ${column} DESC LIMIT 1 FOR UPDATE`,
    [`${p}%`]
  );
  const n = rows.length ? parseInt(rows[0].v.slice(p.length), 10) + 1 : 1;
  return p + String(n).padStart(5, '0');
}
module.exports = { nextNumber };
