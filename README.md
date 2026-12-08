# GuitarCare

GuitarCare helps guitar owners keep track of their instruments. You can record each setup, string change, cleaning and repair, view each guitar's service history, and schedule upcoming maintenance with Google Calendar.

| Layer | Technology |
|---|---|
| Frontend | React 19, Vite 6, React Router 7, Axios, lucide-react |
| Backend | Java 21, Spring Boot 4.1, Spring Security, Spring Data JPA, Bean Validation |
| Database | Supabase PostgreSQL (session pooler) |
| External system 1 | **Cloudinary**: signed image uploads from the backend, with local-storage fallback |
| External system 2 | **Google Calendar**: OAuth 2.0 + Calendar API v3 from the backend, with a pre-filled event-link fallback |
| Tests | JUnit 5, Spring Boot Test, MockMvc, MockRestServiceServer, H2 (in-memory) |

---

## 1. Quick start

### Prerequisites
- Java 21, Node.js 20+ and npm
- A Supabase project with the migrations in `supabase/migrations/` applied (in filename order)

### Backend
```powershell
cd backend
Copy-Item .env.example .env      # then edit .env and fill in your real values
.\mvnw.cmd spring-boot:run       # macOS/Linux: ./mvnw spring-boot:run
```
On startup, Spring Boot loads `backend/.env` automatically through `spring.config.import`. Real environment variables take precedence over it. **`.env` is git-ignored. Never commit it.**

- API: `http://localhost:8080`, health check: `http://localhost:8080/api/health`

### Frontend
```powershell
cd frontend
npm install
npm run dev
```
Open `http://localhost:5173`. Vite proxies `/api` to the backend, so the browser only ever talks to its own origin. The frontend holds **no secrets**.

---

## 2. Running the backend tests

```powershell
cd backend
.\mvnw.cmd test          # Windows
./mvnw test              # macOS / Linux
```

Tests run against an **in-memory H2 database** (`backend/src/test/resources/application.properties`), so they need no Supabase credentials or network access. External systems are simulated with `MockRestServiceServer`.

Current result: **Tests run: 31, Failures: 0, Errors: 0**.

| Suite | What it covers |
|---|---|
| `core/CoreFeatureHardeningTests` (14) | Valid create (201 + DTO), invalid input (400 + field errors), unauthenticated (401), another user's guitar and schedule (404), missing CSRF token (403), double booking (409), duplicate guitar (409), past due date (400), maintenance dated before the purchase date (400), completing a schedule writes a record in one transaction, cascade delete, pagination limits, malformed JSON / bad UUID / external photo URL (400) |
| `auth/AccountHardeningTests` (5) | BCrypt hashing and no password hash in responses, duplicate email (409), weak password (400), wrong password (401), the session ID stays stable across requests, session for a deleted user (401) |
| `integration/ExternalIntegrationFailureTests` (8) | Cloudinary 5xx and timeout fall back to local storage, Cloudinary success, non-image bytes rejected, Google Calendar outage returns 503 with a fallback link, token-refresh timeout, revoked access, success |
| `integration/CalendarEndpointFailureTests` (3) | Calendar sync through the real API returns 503 JSON with `fallbackUrl`, upload works without Cloudinary, upload requires authentication |
| `BackendApplicationTests` (1) | Spring context starts |

Frontend checks: `npm run lint` and `npm run build`.

---

## 3. Configuration (`backend/.env`)

| Variable | Required | Purpose |
|---|---|---|
| `SUPABASE_DB_URL` / `SUPABASE_DB_USERNAME` / `SUPABASE_DB_PASSWORD` | yes | PostgreSQL session-pooler connection |
| `APP_PUBLIC_URL` | no (default `http://localhost:5173`) | Used to build links in password-reset emails and OAuth redirects |
| `CORS_ALLOWED_ORIGINS` | no | Comma-separated list of exact origins (`*` is rejected) |
| `SESSION_TIMEOUT` | no (default `30m`) | Sessions expire after this much inactivity |
| `CLOUDINARY_CLOUD_NAME` / `_API_KEY` / `_API_SECRET` | no | Photos are stored locally in `backend/uploads/` when these are not set |
| `GOOGLE_CLIENT_ID` / `GOOGLE_CLIENT_SECRET` / `GOOGLE_REDIRECT_URI` | no | Without them, schedules open as pre-filled Google Calendar links |
| `MAIL_HOST` / `MAIL_PORT` / `MAIL_USERNAME` / `MAIL_PASSWORD` / `MAIL_FROM` | no | Without SMTP, the password-reset link is printed in the backend log |

### Google Calendar setup (optional)
1. In Google Cloud Console, enable the **Google Calendar API** and create an **OAuth client ID** of type *Web application*.
2. Add `http://localhost:5173/api/integrations/google-calendar/callback` as an authorized redirect URI.
3. Put the client ID and secret in `backend/.env`, then restart the backend.
4. In the app, open **Schedules** and click **Connect**. After that, **Google Calendar** on a schedule creates the event through the API.

### Cloudinary setup (optional)
Copy the cloud name, API key and API secret from the Cloudinary dashboard into `backend/.env`. The backend signs each upload, so the secret never reaches the browser.

---

## 4. Hardening summary

**Validation and errors**
- Bean Validation on every request DTO, with clear messages. Business rules live in the service layer: no double booking, no duplicate guitars, no maintenance dated before the purchase date, no past due dates, and completed or cancelled schedules are locked.
- A global `@RestControllerAdvice` returns one JSON shape: `{timestamp, status, error, message, path, fieldErrors?, fallbackUrl?}`, using the statuses 400, 401, 403, 404, 405, 409, 413, 415, 500 and 503. Stack traces are never returned.

**Security**
- Every `/api/**` endpoint requires `ROLE_USER`, enforced both by URL rules and by `@PreAuthorize` on the controllers.
- Records are owner-scoped: each query filters by the signed-in user. A record that belongs to someone else returns **404**.
- Passwords are hashed with BCrypt (strength 12).
- Sessions use HTTP-only cookies, rotate on login and expire after inactivity. When the API answers 401, React redirects to `/login` and shows a "session expired" message.
- CSRF protection uses a double-submit cookie. CORS allows only exact origins.
- Responses are DTOs only, so password hashes, owner IDs and OAuth tokens are never serialized.

**Data integrity**
- Foreign keys with `ON DELETE CASCADE`, check constraints, and unique indexes that prevent double booking at the database level (`supabase/migrations/20261208000100_hardening_constraints.sql`).
- JPA relationships use `@OnDelete(CASCADE)`. Multi-step operations run in `@Transactional`.
- List endpoints are paginated, with a page size between 1 and 50.
- React disables submit buttons while saving and asks for confirmation before every delete.

**External integrations**
- Both external systems are called **from the backend only**, with a 5 s connect timeout and a 15 s read timeout. Errors are logged.
- When an external system fails, the user gets a clear message and a fallback: local photo storage, or a pre-filled calendar link.
- Uploads are checked by both MIME type and magic bytes, and are limited to 5 MB.

---

## 5. API overview

| Method | Path | Notes |
|---|---|---|
| POST | `/api/auth/register`, `/api/auth/login`, `/api/auth/logout` | public |
| GET | `/api/auth/me`, `/api/csrf`, `/api/health` | public |
| GET/PUT | `/api/account/profile`; POST `/api/account/change-password` | authenticated |
| POST | `/api/account/forgot-password`, `/api/account/reset-password` | public |
| GET | `/api/dashboard` | summary counts, upcoming schedules, recent activity |
| GET/POST | `/api/guitars?page&size&q` | paginated, searchable |
| GET/PUT/DELETE | `/api/guitars/{id}` | owner-scoped |
| GET/POST | `/api/guitars/{id}/maintenance` | paginated history |
| PUT/DELETE | `/api/maintenance/{id}` | |
| POST | `/api/guitars/{id}/schedules` | |
| GET | `/api/schedules?status&guitarId&page&size` | |
| PUT/DELETE | `/api/schedules/{id}`; PATCH `/api/schedules/{id}/status` | completing a schedule also logs a maintenance record |
| POST | `/api/uploads/image` | multipart; Cloudinary or local fallback |
| GET/POST/DELETE | `/api/integrations/google-calendar/...` | status, connect, callback, disconnect |
| POST | `/api/schedules/{id}/calendar` | creates a Google Calendar event (503 + `fallbackUrl` on failure) |

---

## 6. Git workflow

- `main`: stable releases only. No direct commits.
- `develop`: the integration branch.
- Work branches are created from `develop` and merged back through pull requests:
  `hardening/security-validation`, `hardening/integration-resilience`, `test/core-feature-tests`, `fix/iss-02-photo-upload-ui`, `docs/hardening-report`.
- After the work branches are merged, open a release pull request from `develop` into `main`. Do not delete merged branches.

## 7. Documentation
- `docs/GuitarCare-Mingoy-Ian Oliver-G01-Hardening.pdf`: Project Hardening Report
- `docs/Increment-2-Completion-Report.pdf`, `docs/Increment-3-Completion-Report.pdf`
