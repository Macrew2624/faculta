require('dotenv').config();
const { createApp } = require('./app');
const { db, databasePath } = require('./db/database');

const port = Number(process.env.PORT || 3000);
if (!Number.isInteger(port) || port < 1 || port > 65535) {
  throw new Error('PORT must be an integer between 1 and 65535.');
}
if (!process.env.JWT_SECRET || process.env.JWT_SECRET.length < 32) {
  throw new Error('JWT_SECRET must be set to a secret of at least 32 characters. Copy .env.example to .env and replace the example secret.');
}

const app = createApp();
const server = app.listen(port, '0.0.0.0', () => {
  console.log(`MovieVault API listening on http://localhost:${port}`);
  console.log(`SQLite database: ${databasePath}`);
});

function shutdown() {
  server.close(() => {
    db.close();
    process.exit(0);
  });
}

process.on('SIGINT', shutdown);
process.on('SIGTERM', shutdown);
