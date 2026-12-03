const { z } = require('zod');

const emailSchema = z.string().trim().email().max(254).transform((value) => value.toLowerCase());
const passwordSchema = z.string()
  .min(8, 'Password must contain at least 8 characters.')
  .max(72, 'Password must not exceed bcrypt’s 72-byte limit.')
  .refine((value) => Buffer.byteLength(value, 'utf8') <= 72, 'Password must not exceed bcrypt’s 72-byte limit.');

const registerSchema = z.object({
  username: z.string().trim().min(3).max(30).regex(/^[a-zA-Z0-9_]+$/, 'Username may contain only letters, numbers, and underscores.'),
  email: emailSchema,
  password: passwordSchema,
}).strict();

const loginSchema = z.object({
  email: emailSchema,
  password: passwordSchema,
}).strict();

const movieFields = {
  title: z.string().trim().min(1).max(200),
  director: z.string().trim().max(120).nullable(),
  genre: z.string().trim().max(80).nullable(),
  releaseYear: z.number().int().min(1888).max(new Date().getUTCFullYear() + 10).nullable(),
  rating: z.number().min(0).max(10).nullable(),
  description: z.string().trim().max(5000).nullable(),
  posterUrl: z.string().trim().url().max(2048)
    .refine((value) => ['http:', 'https:'].includes(new URL(value).protocol), 'Poster URL must use HTTP or HTTPS.')
    .nullable(),
  watched: z.boolean(),
};

const createMovieSchema = z.object({
  title: movieFields.title,
  director: movieFields.director.optional().default(null),
  genre: movieFields.genre.optional().default(null),
  releaseYear: movieFields.releaseYear.optional().default(null),
  rating: movieFields.rating.optional().default(null),
  description: movieFields.description.optional().default(null),
  posterUrl: movieFields.posterUrl.optional().default(null),
  watched: movieFields.watched.optional().default(false),
}).strict();

const updateMovieSchema = z.object(movieFields).partial().strict()
  .refine((movie) => Object.keys(movie).length > 0, 'Provide at least one movie field to update.');

const idSchema = z.string().regex(/^[1-9]\d*$/).transform(Number)
  .refine(Number.isSafeInteger, 'Movie ID must be a positive integer.');

function validate(schema, value) {
  const result = schema.safeParse(value);
  if (!result.success) {
    const error = new Error('Request validation failed.');
    error.statusCode = 400;
    error.code = 'VALIDATION_ERROR';
    error.expose = true;
    error.details = result.error.issues.map(({ path, message }) => ({ path: path.join('.'), message }));
    throw error;
  }
  return result.data;
}

module.exports = { registerSchema, loginSchema, createMovieSchema, updateMovieSchema, idSchema, validate };
