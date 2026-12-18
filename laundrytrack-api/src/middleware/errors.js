const { AppError } = require('../utils/errors');

const notFound = (req, res) =>
  res.status(404).json({ error: { code: 'NOT_FOUND', message: 'Route not found' } });

// Error format from SRS 7.3: {"error": {"code": "...", "message": "..."}}
const errorHandler = (err, req, res, next) => {
  if (err instanceof AppError) {
    return res.status(err.status).json({ error: { code: err.code, message: err.message } });
  }
  if (err.type === 'entity.parse.failed') {
    return res.status(400).json({ error: { code: 'BAD_REQUEST', message: 'Invalid JSON body' } });
  }
  if (err.code === 'ER_DUP_ENTRY') {
    return res.status(409).json({ error: { code: 'CONFLICT', message: 'A record with the same unique value already exists' } });
  }
  if (['ECONNREFUSED', 'ENOTFOUND', 'ECONNRESET', 'PROTOCOL_CONNECTION_LOST'].includes(err.code)) {
    return res.status(503).json({
      error: { code: 'DATABASE_UNAVAILABLE', message: 'Cannot reach MySQL. Start MySQL in XAMPP, then try again.' },
    });
  }
  console.error(err);
  res.status(500).json({ error: { code: 'SERVER_ERROR', message: 'Something went wrong' } });
};

module.exports = { notFound, errorHandler };
