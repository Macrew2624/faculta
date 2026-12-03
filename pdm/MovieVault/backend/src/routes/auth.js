const { Router } = require('express');
const bcrypt = require('bcryptjs');
const jwt = require('jsonwebtoken');
const { rateLimit } = require('express-rate-limit');
const { db } = require('../db/database');
const { registerSchema, loginSchema, validate } = require('../validation/schemas');

const router = Router();
const authLimiter = rateLimit({
  windowMs: 15 * 60 * 1000,
  limit: 30,
  standardHeaders: 'draft-8',
  legacyHeaders: false,
  message: { success: false, error: { code: 'RATE_LIMITED', message: 'Too many authentication attempts. Try again later.' } },
});

function createToken(user) {
  return jwt.sign(
    { username: user.username },
    process.env.JWT_SECRET,
    { subject: String(user.id), expiresIn: process.env.JWT_EXPIRES_IN || '7d', algorithm: 'HS256' },
  );
}

router.post('/register', authLimiter, async (req, res) => {
  const input = validate(registerSchema, req.body);
  const passwordHash = await bcrypt.hash(input.password, 12);

  try {
    const result = db.prepare('INSERT INTO Users (username, email, password) VALUES (?, ?, ?)')
      .run(input.username, input.email, passwordHash);
    const user = { id: Number(result.lastInsertRowid), username: input.username, email: input.email };
    return res.status(201).json({ success: true, data: { user, token: createToken(user) } });
  } catch (error) {
    if (error.code === 'SQLITE_CONSTRAINT_UNIQUE' || error.errcode === 2067) {
      return res.status(409).json({ success: false, error: { code: 'ACCOUNT_EXISTS', message: 'That username or email is already registered.' } });
    }
    throw error;
  }
});

router.post('/login', authLimiter, async (req, res) => {
  const input = validate(loginSchema, req.body);
  const record = db.prepare('SELECT id, username, email, password FROM Users WHERE email = ? COLLATE NOCASE')
    .get(input.email);

  if (!record || !(await bcrypt.compare(input.password, record.password))) {
    return res.status(401).json({ success: false, error: { code: 'INVALID_CREDENTIALS', message: 'Email or password is incorrect.' } });
  }

  const user = { id: record.id, username: record.username, email: record.email };
  return res.json({ success: true, data: { user, token: createToken(user) } });
});

module.exports = router;
