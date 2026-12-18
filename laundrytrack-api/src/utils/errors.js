class AppError extends Error {
  constructor(status, code, message) {
    super(message);
    this.status = status;
    this.code = code;
  }
}
const E = {
  badRequest: (m = 'Invalid input') => new AppError(400, 'BAD_REQUEST', m),
  unauthorized: (m = 'Not logged in') => new AppError(401, 'UNAUTHORIZED', m),
  forbidden: (m = 'Not allowed') => new AppError(403, 'FORBIDDEN', m),
  notFound: (m = 'Not found') => new AppError(404, 'NOT_FOUND', m),
  conflict: (m = 'Conflict') => new AppError(409, 'CONFLICT', m),
};
module.exports = { AppError, E };
