function notFound(req, res) {
  res.status(404).json({
    success: false,
    error: { code: 'NOT_FOUND', message: `Route ${req.method} ${req.originalUrl} was not found.` },
  });
}

function errorHandler(err, req, res, next) { // eslint-disable-line no-unused-vars
  if (res.headersSent) return next(err);

  if (err.type === 'entity.parse.failed') {
    return res.status(400).json({ success: false, error: { code: 'INVALID_JSON', message: 'Request body must contain valid JSON.' } });
  }
  if (err.type === 'entity.too.large') {
    return res.status(413).json({ success: false, error: { code: 'BODY_TOO_LARGE', message: 'Request body is too large.' } });
  }

  if (!err.statusCode || err.statusCode >= 500) console.error(err);
  return res.status(err.statusCode || 500).json({
    success: false,
    error: {
      code: err.code || 'INTERNAL_ERROR',
      message: err.statusCode && err.expose ? err.message : 'An unexpected server error occurred.',
      ...(err.statusCode && err.expose && err.details ? { details: err.details } : {}),
    },
  });
}

module.exports = { notFound, errorHandler };
