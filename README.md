# Claim Denial Predictor (Phase 1)

Pre-submission synthetic claim checker with deterministic denial rules, check history, and a React + Spring Boot monorepo.

> **Synthetic Data Only**: All patients, insurers (`AetherHealth Synthetic`), procedure codes (`SYN-*`), and diagnosis codes (`SDX-*`) are invented for demonstration.

## Structure
- `docker-compose.yml` — PostgreSQL (`pgvector/pgvector:pg16`)
- `backend/` — Java 21, Spring Boot, Maven, Flyway, Spring Security
- `frontend/` — React, TypeScript, Vite

## Quick Start
1. Start Postgres: `docker compose up -d`
2. Run backend: `cd backend && mvn spring-boot:run`
3. Run frontend: `cd frontend && npm install && npm run dev`
4. Demo login: `demo` / `demo123`
