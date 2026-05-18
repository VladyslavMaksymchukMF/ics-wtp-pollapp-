# ics-wtp-pollapp

A polling web application built with Spring Boot (backend) and React + Vite (frontend), containerised with Docker.

## Stack

Layer    | Technology                        

Backend  | Java 21, Spring Boot 3, JPA       
Frontend | React 18, Vite 5                  
Database | PostgreSQL 16                     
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

## Getting started

### Run everything with Docker Compose

```bash
docker-compose up --build
```
**Backend**
```bash
cd myproject-backend
./mvnw spring-boot:run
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
