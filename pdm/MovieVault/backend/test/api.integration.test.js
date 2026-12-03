const assert = require('node:assert/strict');
const fs = require('node:fs');
const os = require('node:os');
const path = require('node:path');
const test = require('node:test');

const tempDirectory = fs.mkdtempSync(path.join(os.tmpdir(), 'movievault-api-'));
process.env.DATABASE_PATH = path.join(tempDirectory, 'integration.sqlite');
process.env.JWT_SECRET = 'integration-test-secret-that-is-at-least-32-characters';

const { createApp } = require('../src/app');
const { db } = require('../src/db/database');

test('authenticates users and scopes movie CRUD to the owner', async (t) => {
  const server = createApp().listen(0, '127.0.0.1');
  await new Promise((resolve) => server.once('listening', resolve));
  const baseUrl = `http://127.0.0.1:${server.address().port}`;
  t.after(async () => {
    await new Promise((resolve, reject) => server.close((error) => error ? reject(error) : resolve()));
    db.close();
    fs.rmSync(tempDirectory, { recursive: true, force: true });
  });

  async function request(method, route, { token, body } = {}) {
    const includeBody = body !== undefined && method !== 'GET' && method !== 'HEAD';
    const response = await fetch(`${baseUrl}${route}`, {
      method,
      headers: {
        ...(includeBody ? { 'Content-Type': 'application/json' } : {}),
        ...(token ? { Authorization: `Bearer ${token}` } : {}),
      },
      ...(includeBody ? { body: JSON.stringify(body) } : {}),
    });
    return { status: response.status, json: await response.json() };
  }

  const registeredA = await request('POST', '/api/auth/register', {
    body: { username: 'movie_fan_a', email: 'a@example.com', password: 'a-secure-password' },
  });
  assert.equal(registeredA.status, 201);
  const tokenA = registeredA.json.data.token;
  assert.ok(tokenA);

  const registeredB = await request('POST', '/api/auth/register', {
    body: { username: 'movie_fan_b', email: 'b@example.com', password: 'another-password' },
  });
  assert.equal(registeredB.status, 201);
  const tokenB = registeredB.json.data.token;

  const loggedIn = await request('POST', '/api/auth/login', {
    body: { email: 'a@example.com', password: 'a-secure-password' },
  });
  assert.equal(loggedIn.status, 200);
  assert.ok(loggedIn.json.data.token);

  const invalidLogin = await request('POST', '/api/auth/login', {
    body: { email: 'a@example.com', password: 'incorrect-password' },
  });
  assert.equal(invalidLogin.status, 401);
  assert.equal((await request('GET', '/api/movies')).status, 401);

  const created = await request('POST', '/api/movies', {
    token: tokenA,
    body: { title: 'Arrival', director: 'Denis Villeneuve', genre: 'Science Fiction', releaseYear: 2016, rating: 7.9, description: 'A linguist makes contact.', posterUrl: null, watched: false },
  });
  assert.equal(created.status, 201);
  const movieId = created.json.data.id;
  assert.equal(created.json.data.userId, registeredA.json.data.user.id);

  assert.equal((await request('GET', '/api/movies', { token: tokenB })).json.data.length, 0);
  for (const [method, route] of [
    ['GET', `/api/movies/${movieId}`],
    ['PUT', `/api/movies/${movieId}`],
    ['DELETE', `/api/movies/${movieId}`],
  ]) {
    const forbiddenOwnerAccess = await request(method, route, { token: tokenB, body: { title: 'Changed by another user' } });
    assert.equal(forbiddenOwnerAccess.status, 404, `${method} ${route} must be hidden from non-owners`);
  }

  const invalidMovie = await request('POST', '/api/movies', { token: tokenA, body: { title: '', releaseYear: 1800, rating: 11 } });
  assert.equal(invalidMovie.status, 400);

  const listed = await request('GET', '/api/movies', { token: tokenA });
  assert.equal(listed.status, 200);
  assert.equal(listed.json.data.length, 1);

  const updated = await request('PUT', `/api/movies/${movieId}`, {
    token: tokenA,
    body: { title: 'Arrival (Updated)', watched: true },
  });
  assert.equal(updated.status, 200);
  assert.equal(updated.json.data.title, 'Arrival (Updated)');
  assert.equal(updated.json.data.watched, true);

  const fetched = await request('GET', `/api/movies/${movieId}`, { token: tokenA });
  assert.equal(fetched.status, 200);
  assert.equal(fetched.json.data.title, 'Arrival (Updated)');

  const deleted = await request('DELETE', `/api/movies/${movieId}`, { token: tokenA });
  assert.equal(deleted.status, 200);
  assert.equal((await request('GET', `/api/movies/${movieId}`, { token: tokenA })).status, 404);
});
