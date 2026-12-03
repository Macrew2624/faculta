const { Router } = require('express');
const { db } = require('../db/database');
const { requireAuth } = require('../middleware/auth');
const { createMovieSchema, updateMovieSchema, idSchema, validate } = require('../validation/schemas');

const router = Router();
router.use(requireAuth);

const movieColumns = `
  id, title, director, genre, releaseYear, rating, description, posterUrl,
  watched, createdAt, userId
`;

function serializeMovie(movie) {
  return { ...movie, watched: Boolean(movie.watched) };
}

function getOwnedMovie(id, userId) {
  // Include owner ID in every lookup so another user's movie is indistinguishable from a missing one.
  return db.prepare(`SELECT ${movieColumns} FROM Movies WHERE id = ? AND userId = ?`).get(id, userId);
}

router.get('/', (req, res) => {
  const movies = db.prepare(`SELECT ${movieColumns} FROM Movies WHERE userId = ? ORDER BY createdAt DESC, id DESC`)
    .all(req.user.id)
    .map(serializeMovie);
  return res.json({ success: true, data: movies });
});

router.get('/:id', (req, res) => {
  const id = validate(idSchema, req.params.id);
  const movie = getOwnedMovie(id, req.user.id);
  if (!movie) return res.status(404).json({ success: false, error: { code: 'MOVIE_NOT_FOUND', message: 'Movie not found.' } });
  return res.json({ success: true, data: serializeMovie(movie) });
});

router.post('/', (req, res) => {
  const movie = validate(createMovieSchema, req.body);
  const result = db.prepare(`
    INSERT INTO Movies (title, director, genre, releaseYear, rating, description, posterUrl, watched, userId)
    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
  `).run(
    movie.title, movie.director, movie.genre, movie.releaseYear, movie.rating,
    movie.description, movie.posterUrl, Number(movie.watched), req.user.id,
  );
  const saved = getOwnedMovie(Number(result.lastInsertRowid), req.user.id);
  return res.status(201).json({ success: true, data: serializeMovie(saved) });
});

router.put('/:id', (req, res) => {
  const id = validate(idSchema, req.params.id);
  const changes = validate(updateMovieSchema, req.body);
  const current = getOwnedMovie(id, req.user.id);
  if (!current) return res.status(404).json({ success: false, error: { code: 'MOVIE_NOT_FOUND', message: 'Movie not found.' } });

  const columns = Object.keys(changes);
  const assignments = columns.map((column) => `${column} = ?`).join(', ');
  const values = columns.map((column) => column === 'watched' ? Number(changes[column]) : changes[column]);
  db.prepare(`UPDATE Movies SET ${assignments} WHERE id = ? AND userId = ?`)
    .run(...values, id, req.user.id);

  return res.json({ success: true, data: serializeMovie(getOwnedMovie(id, req.user.id)) });
});

router.delete('/:id', (req, res) => {
  const id = validate(idSchema, req.params.id);
  const result = db.prepare('DELETE FROM Movies WHERE id = ? AND userId = ?').run(id, req.user.id);
  if (result.changes === 0) return res.status(404).json({ success: false, error: { code: 'MOVIE_NOT_FOUND', message: 'Movie not found.' } });
  return res.json({ success: true, data: { id } });
});

module.exports = router;
