# ics-wtp-pollapp

A polling web application built with Spring Boot (backend) and React + Vite (frontend), containerised with Docker.

## Stack

Layer    | Technology                        

Backend  | Java 21, Spring Boot 3, JPA       
Frontend | React 18, Vite 5                  
Database | MariaDB
Runtime  | Docker / Docker Compose           

## Project structure

```
ics-wtp-pollapp/
├── docker-compose.yml
├── myproject-backend/       # Spring Boot app
│   ├── db/                  # DB-only compose + local data volume
│   ├── src/
│   └── pom.xml
└── myproject-frontend/      # React + Vite app
    ├── src/
    └── nginx.conf
```

## Migrating from PostgreSQL

If you have a previous `myproject-backend/db/db-data` directory created by the old PostgreSQL setup, delete it before starting MariaDB — the data formats are incompatible:

```bash
rm -rf myproject-backend/db/db-data
```

## Getting started

### Run everything with Docker Compose

```bash
docker-compose up --build
```
**Backend** (against the dev-only DB compose which exposes port 3307)
```bash
cd myproject-backend
DB_PORT=3307 ./mvnw spring-boot:run
```

**Frontend**
```bash
cd myproject-frontend
npm install
npm run dev
```

**Database only**
```bash
cd myproject-backend/db
docker-compose up -d
```
