# ics-wtp-pollapp

A polling web application built with Spring Boot (backend) and React + Vite (frontend), containerised with Docker.

## Stack

| Layer    | Technology                                          |
|----------|-----------------------------------------------------|
| Backend  | Java 25, Spring Boot 4, Spring Security, Spring JPA |
| Frontend | React 18, Vite 5, React Router, Bootstrap 5         |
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
│   │   │   ├── config/              # Security & CORS config, SchemaCleanup
│   │   │   ├── controller/          # AuthController, PollController, AnswerController
│   │   │   ├── dto/                 # Request / response DTOs
│   │   │   ├── exception/           # ConflictException, NotFoundException
│   │   │   ├── model/               # User, Poll, Question, Answer, AnswerType
│   │   │   ├── repository/          # UserRepository, PollRepository, AnswerRepository
│   │   │   └── service/             # UserService, PollService, AnswerService
│   │   └── test/                    # JUnit 5 + Mockito unit tests (H2 in-memory)
│   └── pom.xml
└── myproject-frontend/
    ├── src/
    │   ├── api/                     # auth.js, polls.js (fetch wrappers)
    │   ├── components/              # Navbar
    │   └── pages/                   # LoginPage, RegisterPage, HomePage,
    │                                #   CreatePollPage, PollDetailPage
    ├── nginx.conf
    └── package.json
```

## Domain model

```
User ──< Poll >── Question ──< Answer >── User (respondent)
         │
         └── invited_users (ManyToMany → User)
```

- **User** — `username` (3–50 chars), `email`, `password` (BCrypt)
- **Poll** — `title` (unique, max 200), `description`, `dueDate`, `finished`, linked to a creator
- **Question** — `questionText`, `answerType` (`TEXT` | `BOOLEAN` | `NUMERIC`), belongs to a Poll
- **Answer** — `value` (string), linked to a Question and a respondent User

## API reference

Authentication uses **HTTP Basic** on every protected request.

### Auth

| Method | Path                 | Auth     | Description                |
|--------|----------------------|----------|----------------------------|
| POST   | `/api/auth/register` | public   | Register a new user        |
| GET    | `/api/auth/me`       | required | Get the authenticated user |

### Polls

| Method | Path                              | Auth     | Description                                    |
|--------|-----------------------------------|----------|------------------------------------------------|
| GET    | `/api/polls`                      | required | List polls created by the authenticated user   |
| POST   | `/api/polls`                      | required | Create a poll with questions                   |
| GET    | `/api/polls/invited`              | required | List polls the user is invited to (unanswered) |
| GET    | `/api/polls/public`               | required | List active public polls open to the user      |
| GET    | `/api/polls/{id}`                 | required | Get a single poll by ID                        |
| PUT    | `/api/polls/{id}`                 | required | Update title / description / dueDate (creator) |
| POST   | `/api/polls/{id}/invites`         | required | Invite a user to a poll (creator, max 3)       |
| DELETE | `/api/polls/{id}/invites/{user}`  | required | Remove an invited user (creator)               |
| POST   | `/api/polls/{id}/finish`          | required | Close a poll (creator)                         |

### Answers

| Method | Path                         | Auth     | Description                                 |
|--------|------------------------------|----------|---------------------------------------------|
| POST   | `/api/polls/{id}/answers`    | required | Submit answers for a poll (invited users)   |
| GET    | `/api/polls/{id}/answers`    | required | Get all answers per question (creator only) |
| GET    | `/api/polls/{id}/my-answers` | required | Get the current user's submitted answers    |
| GET    | `/api/polls/{id}/aggregates` | required | Get aggregated results (creator only)       |

| GET    | `/api/users/me/stats`        | required | Get statistics for the current user         |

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
    { "questionText": "Do you like pizza?",           "answerType": "BOOLEAN" },
    { "questionText": "How many people in your team?","answerType": "NUMERIC" },
    { "questionText": "Any dietary restrictions?",    "answerType": "TEXT"    }
  ]
}
```

### Submit answers — request body

```json
{
  "answers": [
    { "questionId": 1, "value": "true" },
    { "questionId": 2, "value": "5"    },
    { "questionId": 3, "value": "none" }
  ]
}
```

## Frontend pages

| Path          | Access    | Description                                              |
|---------------|-----------|----------------------------------------------------------|
| `/`           | protected | Dashboard — My Polls, Polls I'm Invited To, Public Polls |
| `/login`      | public    | HTTP Basic credentials form                              |
| `/register`   | public    | Registration form                                        |
| `/polls/new`  | protected | Poll creation form with questions                        |
| `/polls/:id`  | protected | Poll detail — invite, edit, finish, submit/view answers  |
| `/profile`    | protected | User profile — username, email, statistics               |

The poll detail page shows different content depending on the role:

- **Creator** — edit poll, manage invites, finish poll, view all answers and aggregated results
- **Invited user (not answered)** — answer form with inputs per question type
- **Invited user (answered)** — read-only view of own submitted answers

Credentials are stored in `sessionStorage`; clearing them (logout) immediately invalidates the session client-side.

## Extra features

### 1. Client-side pagination

Poll lists on the home page are paginated at **5 items per page**. Both "My Polls" and "Polls I'm Invited To" sections have independent Previous / Next controls. No backend changes required — the full list is fetched once and sliced in the browser.

### 2. User Profile with statistics

A new `/profile` page (linked from the navigation bar) shows:
- The authenticated user's username and email
- **Polls created** — count of polls where the user is the creator
- **Polls answered** — count of distinct polls where the user has submitted at least one answer

Backend endpoint: `GET /api/users/me/stats` → `{ createdCount, participatedCount }`.
The answered count is computed with a `COUNT(DISTINCT poll_id)` JPQL query over the `Answer` table.

### 3. Public polls

When creating a poll, a **"Make this poll public"** checkbox is available. Public polls:
- Appear in a **"Public Polls"** section on every authenticated user's dashboard — no link or invite needed (`GET /api/polls/public`; finished polls and the user's own, invited, and already-answered polls are filtered out)
- Are also accessible by direct link (`/polls/:id`) to **any authenticated user**
- Show a **"Public"** badge and a **copy-link** button on the detail page
- Allow any authenticated user **except the creator** to **submit answers once** (the existing unique constraint on `(question_id, respondent_id)` prevents double submission automatically)
- The invite limit (max 3) still applies to explicit invites; public participants are unlimited

Access logic: `canParticipate = (isPublic OR isInvited) AND NOT isCreator`

## Getting started

### Run everything with Docker Compose

```bash
docker-compose up --build
```

| Service  | URL                                   |
|----------|---------------------------------------|
| Frontend | http://localhost                      |
| Backend  | http://localhost:8080                 |
| DB       | localhost:3308 (MariaDB)              |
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

Tests use an H2 in-memory database and Mockito. No running MariaDB instance is required.

Test coverage is enforced at **80 % line coverage** via JaCoCo (`mvn verify`).

---

## Environment variables

| Variable                | Default            | Description                     |
|-------------------------|--------------------|---------------------------------|
| `DB_HOST`               | `localhost`        | MariaDB host                    |
| `DB_PORT`               | `3306`             | MariaDB port                    |
| `SPRING_DATASOURCE_URL` | *(set by compose)* | Full JDBC URL (overrides above) |

---

## Notes on data volumes

- Full-stack compose stores DB data in `myproject-backend/db/db-data/`
- Dev-only compose stores data in `myproject-backend/db/db-data-dev/`

If you are switching between two MariaDB versions or had a previous PostgreSQL setup, delete the corresponding data directory before first run — the binary formats are incompatible:

```bash
rm -rf myproject-backend/db/db-data      # full-stack volume
rm -rf myproject-backend/db/db-data-dev  # dev volume
```

---

## AI Usage Disclosure

Approximately **25%** of the work on this project was carried out with the assistance
of an AI coding assistant (Claude Code). The remaining ~75% — including the overall
architecture, the domain and business logic, and all design decisions — was done by
the author.

**Where AI assistance was used (~25%):**

- Generating and refining boilerplate (DTOs, getters/setters, repository method signatures)
- Writing and expanding the unit / controller test suite (JUnit 5 + Mockito)
- Drafting and formatting this `README.md` documentation
- Explaining framework behaviour and suggesting fixes during debugging

**Done independently by the author (~75%):**

- Project idea, requirements and overall architecture (backend / frontend / DB split)
- Domain model and business rules (access control, invite limits, answer validation)
- REST API design and the React frontend
- Integration of all components and final review of AI-generated output

All AI-generated code was read, understood, and verified by the author before being
included in the project.