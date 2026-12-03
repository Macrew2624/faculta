const express = require('express');
const cors = require('cors');
const helmet = require('helmet');
const authRoutes = require('./routes/auth');
const movieRoutes = require('./routes/movies');
const { notFound, errorHandler } = require('./middleware/errors');

function createApp() {
  const app = express();
  const configuredOrigins = (process.env.CORS_ORIGINS || '').split(',').map((origin) => origin.trim()).filter(Boolean);

  app.disable('x-powered-by');
  app.use(helmet());
  app.use(cors({
    origin(origin, callback) {
      if (!origin || configuredOrigins.length === 0 || configuredOrigins.includes(origin)) return callback(null, true);
      return callback(null, false);
    },
  }));
  app.use(express.json({ limit: '32kb' }));

  app.get('/health', (req, res) => res.json({ success: true, data: { status: 'ok' } }));
  app.use('/api/auth', authRoutes);
  app.use('/api/movies', movieRoutes);
  app.use(notFound);
  app.use(errorHandler);
  return app;
}

module.exports = { createApp };
