const config = require('../config');
const { pool } = require('../config/db');

const { sms } = config;

/** Sends one SMS through Semaphore. Throws on any problem; waits at most 10 seconds (NFR-02). */
async function callProvider(mobile, message) {
  const body = new URLSearchParams({ apikey: sms.apiKey, number: mobile, message });
  if (sms.sender) body.set('sendername', sms.sender);
  const res = await fetch(sms.url, { method: 'POST', body, signal: AbortSignal.timeout(sms.timeoutMs) });
  if (!res.ok) throw new Error(`SMS provider returned HTTP ${res.status}`);
  const data = await res.json();
  const first = Array.isArray(data) ? data[0] : data;
  if (!first?.message_id) throw new Error('SMS provider did not accept the message');
  return String(first.message_id);
}

/** Tries to send a saved sms_logs row and stores the result: sent, pending (will retry) or failed. */
async function attempt(row, retryCount) {
  let providerId;
  try {
    providerId = await callProvider(row.mobile_no, row.message);
  } catch (err) {
    const status = retryCount >= sms.maxRetries ? 'failed' : 'pending';
    await pool.query(
      'UPDATE sms_logs SET status = ?, retry_count = ?, last_error = ?, last_attempt_at = NOW() WHERE sms_id = ?',
      [status, retryCount, String(err.message).slice(0, 250), row.sms_id]
    );
    return status;
  }
  await pool.query(
    `UPDATE sms_logs SET status = 'sent', retry_count = ?, provider_msg_id = ?, last_error = NULL,
            sent_at = NOW(), last_attempt_at = NOW() WHERE sms_id = ?`,
    [retryCount, providerId, row.sms_id]
  );
  return 'sent';
}

/** Logs and sends an SMS. Never throws, so the order status is kept whatever happens (NFR-09). */
async function notify({ orderId, mobile, message }) {
  try {
    const problem = !mobile ? 'Customer has no mobile number'
      : !sms.enabled ? 'SMS_ENABLED is not true in .env, so it was not sent' : null;
    const [r] = await pool.query(
      `INSERT INTO sms_logs (order_id, mobile_no, message, status, last_error, last_attempt_at)
       VALUES (?,?,?,?,?,NOW())`,
      [orderId, mobile, message, problem ? 'failed' : 'pending', problem]
    );
    if (!mobile) return 'no_mobile';
    if (!sms.enabled) return 'disabled';
    return await attempt({ sms_id: r.insertId, mobile_no: mobile, message }, 0);
  } catch (err) {
    console.error('SMS logging failed:', err.message);
    return 'failed';
  }
}

/** One retry round: every pending SMS whose last try was at least 5 minutes ago (NFR-09). */
async function retryPending() {
  const [rows] = await pool.query(
    `SELECT sms_id, mobile_no, message, retry_count FROM sms_logs
      WHERE status = 'pending' AND last_attempt_at <= NOW() - INTERVAL ? MINUTE LIMIT 50`,
    [sms.retryAfterMin]
  );
  for (const row of rows) await attempt(row, row.retry_count + 1);
}

/** Looks for SMS to retry every minute while the API is running. */
function startRetryJob() {
  let running = false;
  setInterval(async () => {
    if (!sms.enabled || running) return;
    running = true;
    try {
      await retryPending();
    } catch (err) {
      console.error('SMS retry job error:', err.message);
    } finally {
      running = false;
    }
  }, 60 * 1000).unref();
}

module.exports = { notify, retryPending, startRetryJob };
