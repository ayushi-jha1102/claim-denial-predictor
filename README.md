# Claim Denial Predictor

Pre-submission healthcare claim screening platform built on synthetic data for AetherHealth Synthetic. It evaluates incoming claims against deterministic payer rules in Spring Boot, then asynchronously scores denial risk via Kafka using an XGBoost/SHAP pipeline and `pgvector` policy retrieval.

## Architecture

```mermaid
flowchart LR
    Client["Client / Browser"] -->|"HTTP :3000"| FE["Frontend (Nginx / React :80)"]
    FE -->|"/api/* (HTTP Basic Auth)"| BE["Backend API (Spring Boot 8081:8080)"]

    subgraph Core["Docker Compose Runtime"]
        BE -->|"JPA + Flyway V1-V4"| PG[("PostgreSQL 16 + pgvector :5432")]
        BE -->|"Publish claim.scoring.requested"| KF[["Apache Kafka KRaft :9092"]]
        KF -->|"Consume claim.scoring.requested"| ML["ML Service (FastAPI / XGBoost / SHAP :8001)"]
        ML -->|"Cosine Search policy_chunks"| PG
        ML -->|"Publish claim.scoring.completed"| KF
        KF -->|"Consume claim.scoring.completed (Idempotent)"| BE
    end

    subgraph K8s["Kubernetes (Offline-Verified)"]
        K8["k8s/*.yaml (namespace, postgres, kafka, ml-service, backend, frontend)"]
    end
```

## Services & Ports

| Service | Host -> Container | Role | Status / Notes |
| --- | --- | --- | --- |
| `frontend` | `3000 -> 80` | React UI & Nginx `/api/` proxy | Static SPA + async polling |
| `backend` | `8081 -> 8080` | Spring Boot API, 4 denial rules, Kafka producer/consumer | Mapped to `8081` via `docker-compose.override.yml` |
| `kafka` | `9092 -> 9092` | Apache Kafka 3.8.1 (KRaft single-node) | `healthy` |
| `ml-service` | `8001 -> 8001` | FastAPI, XGBoost + SHAP, `pgvector` RAG | `MOCK` LLM mode when `LLM_API_KEY` is unset |
| `postgres` | `5432 -> 5432` | PostgreSQL 16 + `pgvector` | `healthy` |

## Prerequisites & Quick Start

- **Prerequisites**: Docker, Docker Compose, and Git.
- **Start the stack**:
  ```bash
  cp .env.example .env
  docker compose up -d
  ```
- **Demo login**: `demo` / `demo123` (configurable via `DEMO_USER_PASSWORD`) at `http://localhost:3000`.
- **Avoiding Windows port `8080` conflicts**: On Windows hosts running Oracle `TNSLSNR.EXE` on port `8080`, add a `docker-compose.override.yml` to remap the backend host port:
  ```yaml
  services:
    backend:
      ports: !override
        - "8081:8080"
  ```
- **Clean database initialization**: If the PostgreSQL volume already contains prior schema state or failed migrations, reset it so Flyway `V1`–`V4` run cleanly on an empty schema:
  ```bash
  docker compose down -v
  docker compose up -d
  ```

## Engineering & Verification Snapshot

- **Containers**: `5/5` up (`postgres` and `kafka` reporting `healthy`).
- **Flyway migrations**: `V1`–`V4` applied cleanly on a fresh PostgreSQL volume (`V1` schema, `V2` synthetic seed, `V3` `pgvector` + ML JSON columns, `V4` Kafka `processed_events` idempotency).
- **Health check**: `/actuator/health` returns `401` under HTTP Basic auth.
- **Kubernetes**: `k8s/*.yaml` manifests syntax-verified offline.
- **ML evaluation**: 60/20/20 split on `5,000` synthetic pre-submission claims (`3,000` train / `1,000` validation / `1,000` held-out test); validation-tuned threshold `0.26` achieves test recall `0.8285` and test precision `0.5953` (aligned with the CI baseline).
