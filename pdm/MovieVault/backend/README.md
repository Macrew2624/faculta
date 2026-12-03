# MovieVault API

REST API for MovieVault, built with Node.js, Express, SQLite, bcrypt-compatible password hashing, and JWT authentication.

## Requirements

- Node.js 22.13 or newer (the backend uses Node's built-in `node:sqlite` module)
- npm

## Install and start

From this `backend` directory:

```bash
npm install
```

Copy `.env.example` to `.env`, then set `JWT_SECRET` to a random secret with at least 32 characters. For example, generate one with:

```bash
node -e "console.log(require('node:crypto').randomBytes(48).toString('hex'))"
```

Start the API:

```bash
npm start
```

The server listens on `http://localhost:3000` by default and creates `data/movievault.sqlite` automatically. Use `npm run dev` for Node's watch mode. `PORT`, `JWT_EXPIRES_IN`, `DATABASE_PATH`, and `CORS_ORIGINS` can be set in `.env`.

## Postman quick start

Set a Postman variable `baseUrl` to `http://localhost:3000`.

1. Send `POST {{baseUrl}}/api/auth/register` with **Body → raw → JSON**:

   ```json
   {
     "username": "movie_fan",
     "email": "fan@example.com",
     "password": "a-long-password"
   }
   ```

2. Copy `data.token` from the response. For requests to `/api/movies`, set **Authorization → Bearer Token** to that token. You can also use `POST /api/auth/login` with the same email and password to get a new token.
3. Send `POST {{baseUrl}}/api/movies` with a movie body, for example:

   ```json
   {
     "title": "Arrival",
     "director": "Denis Villeneuve",
     "genre": "Science Fiction",
     "releaseYear": 2016,
     "rating": 7.9,
     "description": "A linguist works to communicate with visitors from space.",
     "posterUrl": "https://example.com/arrival.jpg",
     "watched": true
   }
   ```

4. Use the returned movie `id` with the `GET`, `PUT`, and `DELETE` routes.

## Routes

| Method | Path | Auth | Description |
| --- | --- | --- | --- |
| GET | `/health` | No | Health check |
| POST | `/api/auth/register` | No | Create an account and return a JWT |
| POST | `/api/auth/login` | No | Sign in and return a JWT |
| GET | `/api/movies` | Bearer JWT | List the signed-in user's movies |
| GET | `/api/movies/:id` | Bearer JWT | Get one of the signed-in user's movies |
| POST | `/api/movies` | Bearer JWT | Create a movie owned by the signed-in user |
| PUT | `/api/movies/:id` | Bearer JWT | Update fields on one of the signed-in user's movies |
| DELETE | `/api/movies/:id` | Bearer JWT | Delete one of the signed-in user's movies |

Movie fields: `title` is required on create; `director`, `genre`, `releaseYear`, `rating` (0–10), `description`, `posterUrl`, and `watched` are optional. `PUT` accepts one or more fields. Year must be between 1888 and ten years in the future. `watched` is a JSON boolean.

All responses use JSON. Success responses have `{ "success": true, "data": ... }`; errors have `{ "success": false, "error": { "code": "...", "message": "..." } }`. Validation errors also include `details`. Movie lookups are scoped to the authenticated user; another user's movie returns `404`.

## Android emulator

When the API runs on the same computer as the Android emulator, call it from the app using `http://10.0.2.2:3000` rather than `localhost`. A physical phone should use the computer's LAN IP and be on the same network.

The Android app uses `http://10.0.2.2:3000/` as its debug default. To build for another host, pass the Gradle property `movieVaultApiBaseUrl`, including the trailing slash, for example:

```bash
./gradlew assembleDebug -PmovieVaultApiBaseUrl=http://192.168.1.20:3000/
```

HTTP is enabled only for debug builds; use an HTTPS URL for a release build.
