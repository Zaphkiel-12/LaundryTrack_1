const { E } = require('./errors');

const reqString = (v, name, max = 255) => {
  if (typeof v !== 'string' || !v.trim()) throw E.badRequest(`${name} is required`);
  if (v.trim().length > max) throw E.badRequest(`${name} must be at most ${max} characters`);
  return v.trim();
};
const optString = (v, name, max = 255) =>
  v === undefined || v === null || v === '' ? null : reqString(v, name, max);

const email = (v) => {
  const s = reqString(v, 'email', 150).toLowerCase();
  if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(s)) throw E.badRequest('email is not valid');
  return s;
};
const password = (v) => {
  if (typeof v !== 'string' || v.length < 8 || v.length > 72)
    throw E.badRequest('password must be 8 to 72 characters');
  return v;
};
const optMobile = (v) => {
  if (v === undefined || v === null || v === '') return null;
  const s = String(v).replace(/[\s-]/g, '');
  if (!/^\+?\d{10,15}$/.test(s)) throw E.badRequest('mobile_number is not valid');
  return s;
};
const mobile = (v) => {
  const m = optMobile(v);
  if (!m) throw E.badRequest('mobile_number is required');
  return m;
};
const id = (v, name = 'id') => {
  const n = Number(v);
  if (!Number.isInteger(n) || n <= 0) throw E.badRequest(`${name} must be a positive integer`);
  return n;
};
const posNumber = (v, name) => {
  const n = Number(v);
  if (v === null || v === '' || !Number.isFinite(n) || n <= 0) throw E.badRequest(`${name} must be greater than 0`);
  if (Math.round(n * 100) / 100 !== n) throw E.badRequest(`${name} can have at most 2 decimal places`);
  if (n > 99999999) throw E.badRequest(`${name} is too large`);
  return n;
};
const nonNegNumber = (v, name) => {
  const n = Number(v);
  if (v === null || v === '' || !Number.isFinite(n) || n < 0) throw E.badRequest(`${name} must be 0 or more`);
  if (Math.round(n * 100) / 100 !== n) throw E.badRequest(`${name} can have at most 2 decimal places`);
  return n;
};
/** A real calendar date written as YYYY-MM-DD. */
const date = (v, name) => {
  const m = /^(\d{4})-(\d{2})-(\d{2})$/.exec(String(v));
  const d = m && new Date(+m[1], m[2] - 1, +m[3]);
  if (!d || d.getMonth() !== m[2] - 1 || d.getDate() !== +m[3]) throw E.badRequest(`${name} must be a date like 2026-12-31`);
  return String(v);
};
/** YYYY-MM-DD, today or earlier. Empty or today gives the current time; an older day gives noon of that day. */
const pastDate = (v, name) => {
  const now = new Date();
  if (v === undefined || v === null || v === '') return now;
  const [y, m, d] = date(v, name).split('-').map(Number);
  const day = new Date(y, m - 1, d);
  if (day > now) throw E.badRequest(`${name} cannot be in the future`);
  return day.toDateString() === now.toDateString() ? now : new Date(y, m - 1, d, 12);
};
const oneOf = (v, list, name) => {
  if (!list.includes(v)) throw E.badRequest(`${name} must be one of: ${list.join(', ')}`);
  return v;
};
const limitOffset = (q) => {
  const limit = Math.min(Math.max(parseInt(q.limit, 10) || 50, 1), 200);
  const offset = Math.max(parseInt(q.offset, 10) || 0, 0);
  return { limit, offset };
};
const toCents = (n) => Math.round(Number(n) * 100);

module.exports = { reqString, optString, email, password, optMobile, mobile, id, posNumber, nonNegNumber, date, pastDate, oneOf, limitOffset, toCents };
