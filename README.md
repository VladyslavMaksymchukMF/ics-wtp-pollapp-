# ics-wtp-pollapp

A polling web application built with Spring Boot (backend) and React + Vite (frontend), containerised with Docker.

## Stack

| Layer    | Technology                                          |
|----------|-----------------------------------------------------|
| Backend  | Java 25, Spring Boot 4, Spring Security, Spring JPA |
| Frontend | React 18, Vite 5, React Router, Bootstrap 3         |
| Database | MariaDB 11                                          |
| API docs | SpringDoc OpenAPI (Swagger UI)                      |
| Runtime  | Docker / Docker Compose                             |

## Project structure

```
ics-wtp-pollapp/
├── docker-compose.yml               # Full-stack compose (frontend + backend + db)
├── myproject-backend/
│   ├── db/
│   │   └── docker-compose.yml       # Dev-only DB (exposes port 3307)
│   ├── src/
│   │   ├── main/java/com/example/pollapp/
│   │   │   ├── config/              # Security & CORS config
│   │   │   ├── controller/          # AuthController, PollController
│   │   │   ├── dto/                 # Request / response DTOs
│   │   │   ├── exception/           # ConflictException, NotFoundException
│   │   │   ├── model/               # User, Poll, Question, AnswerType
│   │   │   ├── repository/          # UserRepository, PollRepository
│   │   │   └── service/             # UserService, PollService
│   │   └── test/                    # JUnit 5 tests (H2 in-memory)
│   └── pom.xml
└── myproject-frontend/
    ├── src/
    │   ├── api/                     # auth.js, polls.js (fetch wrappers)
    │   └── pages/                   # LoginPage, RegisterPage, HomePage, CreatePollPage
    ├── nginx.conf
    └── package.json
```

## Domain model

```
User ──< Poll >── Question
         │
         └── invited_users (ManyToMany → User)
```

- **User** — `username` (3–50 chars), `email`, `password` (BCrypt), `role`
- **Poll** — `title` (unique, max 200), `description`, `dueDate` (future), `finished`, linked to a creator
- **Question** — `questionText`, `answerType` (`TEXT` | `BOOLEAN` | `NUMERIC`), belongs to a Poll

## API reference

Authentication uses **HTTP Basic** on every protected request.

| Method | Path                  | Auth     | Description                  |
|--------|-----------------------|----------|------------------------------|
| POST   | `/api/auth/register`  | public   | Register a new user          |
| GET    | `/api/auth/me`        | required | Get the authenticated user   |
| POST   | `/api/polls`          | required | Create a poll with questions |

Interactive docs (Swagger UI) are available at `http://localhost:8080/swagger-ui.html` when the backend is running.

### Register — request body

```json
{
  "username": "alice",
  "email": "alice@example.com",
  "password": "secret123"
}
```

### Create poll — request body

```json
{
  "title": "Team lunch preferences",
  "description": "Pick your favourite options",
  "dueDate": "2026-07-01T00:00:00",
  "questions": [
    { "questionText": "Do you like pizza?", "answerType": "BOOLEAN" },
    { "questionText": "How many people in your team?", "answerType": "NUMERIC" },
    { "questionText": "Any dietary restrictions?", "answerType": "TEXT" }
  ]
}
```

## Frontend pages

| Path          | Access    | Description                          |
|---------------|-----------|--------------------------------------|
| `/`           | protected | Dashboard — welcome message, links   |
| `/login`      | public    | HTTP Basic credentials form          |
| `/register`   | public    | Registration form                    |
| `/polls/new`  | protected | Poll creation form with questions    |

Credentials are stored in `sessionStorage`; clearing them (logout) immediately invalidates the session client-side.

## Getting started

### Run everything with Docker Compose

```bash
docker-compose up --build
```

| Service  | URL                              |
|----------|----------------------------------|
| Frontend | http://localhost                 |
| Backend  | http://localhost:8080            |
| DB       | localhost:3308 (MariaDB)         |
| Swagger  | http://localhost:8080/swagger-ui.html |

The frontend waits for the backend health-check; the backend waits for the database.

---

### Run backend locally (against dev DB)

Start the dev database first (MariaDB exposed on port 3307):

```bash
cd myproject-backend/db
docker-compose up -d
```

Then run the Spring Boot app:

```bash
cd myproject-backend
DB_PORT=3307 ./mvnw spring-boot:run
```

---

### Run frontend locally

```bash
cd myproject-frontend
npm install
npm run dev        # http://localhost:5173
```

The Vite dev server proxies `/api` to `http://localhost:8080`.

---

## Running tests

```bash
cd myproject-backend
./mvnw test
```

Tests use an H2 in-memory database. No running MariaDB instance is required.

---

## Environment variables

| Variable                | Default               | Description                    |
|-------------------------|-----------------------|--------------------------------|
| `DB_HOST`               | `localhost`           | MariaDB host                   |
| `DB_PORT`               | `3306`                | MariaDB port                   |
| `SPRING_DATASOURCE_URL` | *(set by compose)*    | Full JDBC URL (overrides above)|

---

## Notes on data volumes

- Full-stack compose stores DB data in `myproject-backend/db/db-data/`
- Dev-only compose stores data in `myproject-backend/db/db-data-dev/`

If you are switching between two MariaDB versions or had a previous PostgreSQL setup, delete the corresponding data directory before first run — the binary formats are incompatible:

```bash
rm -rf myproject-backend/db/db-data      # full-stack volume
rm -rf myproject-backend/db/db-data-dev  # dev volume
```