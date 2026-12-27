# Claim Denial Predictor (Synthetic Data Only)

Pre-submission healthcare claim denial risk predictor for **AetherHealth Synthetic** (100% synthetic members, codes, and payer policies — no real PHI/PII).

- **Phase 1**: Spring Boot + PostgreSQL (Flyway) + React UI with 4 deterministic pre-submission denial rules (`INACTIVE_COVERAGE`, `MISSING_PRIOR_AUTH`, `DIAGNOSIS_PROCEDURE_MISMATCH`, `DUPLICATE_CLAIM`).
- **Phase 2**: Python/FastAPI ML service with synthetic pre-submission claim generator, XGBoost classifier, validation-set threshold tuning, SHAP `TreeExplainer` drivers, `sentence-transformers` + PostgreSQL `pgvector` policy RAG, and LLM explanation (with clearly labeled Mock Mode when `LLM_API_KEY` is absent).
- **Phase 3**: Event-driven async scoring over Apache Kafka (`claim.scoring.requested` -> `claim.scoring.completed`), idempotency (`processed_events` + in-memory cache), failure fallbacks, React async polling UI, Dockerfiles, Docker Compose, local `kind` Kubernetes manifests, and GitHub Actions CI.

## Architecture

```mermaid
flowchart LR
    UI["React UI (Nginx / Vite)"] -->|"REST + Async Poll"| BE["Spring Boot Backend"]
    BE -->|"Phase 1 Rules & History"| PG[("PostgreSQL 16 + pgvector")]
    BE -->|"Publish claim.scoring.requested"| KF[["Apache Kafka (KRaft)"]]
    KF -->|"Consume claim.scoring.requested"| ML["Python ML Service (XGBoost + SHAP + RAG)"]
    ML -->|"Cosine Search policy_chunks"| PG
    ML -->|"Publish claim.scoring.completed"| KF
    KF -->|"Consume claim.scoring.completed (Idempotent)"| BE
```

## Demo Login

- **Username**: `demo`
- **Password**: `demo123` (override via `DEMO_USER_PASSWORD`)

## Quick Start (Docker Compose)

1. Copy environment template:
   ```bash
   cp .env.example .env
   ```
2. Build and start PostgreSQL + pgvector, Kafka, ML Service, Backend, and Frontend:
   ```bash
   docker compose up --build -d
   ```
3. Open `http://localhost:3000` (or `http://localhost:8080/api/health` for backend health).

## Local Kubernetes (`kind`)

Build local images, load them into `kind`, and apply `k8s/` manifests:
```bash
kind create cluster --name claim-denial
docker build -t claim-denial-backend:latest ./backend
docker build -t claim-denial-ml-service:latest ./ml-service
docker build -t claim-denial-frontend:latest ./frontend
kind load docker-image claim-denial-backend:latest claim-denial-ml-service:latest claim-denial-frontend:latest --name claim-denial
kubectl apply -f k8s/
```

## Synthetic Evaluation & Verification Status

- **Target thresholds**: Recall ≥ 80% and Precision ≥ 70% on a held-out test set of `1,000` synthetic pre-submission claims (with decision threshold tuned solely on a separate `1,000`-claim validation set).
- **Mock vs. Live LLM**: When `LLM_API_KEY` is unset, explanations run in `MOCK` mode (`[Mock LLM Mode — LLM_API_KEY not configured]`) and cite retrieved `POL-01`..`POL-08` passages without altering the XGBoost score.
- **Phase 3 local verification note**:
  - Host port `8081` maps to backend container port `8080` via `docker-compose.override.yml` (`ports: !override ["8081:8080"]`) to avoid a port conflict with Oracle `TNSLSNR.EXE` on `8080`.
  - Flyway migrations `V1`–`V4` ran cleanly after resetting the PostgreSQL volume.
  - `/actuator/health` returns `401` (protected by HTTP Basic auth).
  - Kubernetes YAML syntax under `k8s/` was verified offline.
  - Running `pytest` inside `ml-service` collected `0` tests (test suite not executed/collected in that container context).

## Screenshots (Placeholders)

- `[Screenshot Placeholder: Claims List & Login Screen]`
- `[Screenshot Placeholder: Claim Results — Phase 1 Rules + Pending Kafka Polling]`
- `[Screenshot Placeholder: Claim Results — XGBoost Score, SHAP Drivers, Policy Citations & Mock LLM Mode]`

## Known Limits

- **Synthetic Data Only**: All patients (`MEM-9001`..`MEM-9004`), procedures (`SYN-1001`..`SYN-5005`), diagnoses (`SDX-*`), and policies (`POL-01`..`POL-08`) are synthetic.
- **Single-Node Dev Infra**: `docker-compose.yml` and `k8s/` use single-replica PostgreSQL and KRaft Kafka without TLS/SASL, unsuitable for production PHI workloads.
- **Offline Test Mode**: In CI/offline runs with `USE_MOCK_EMBEDDINGS=true`, deterministic hash embeddings substitute for `sentence-transformers/all-MiniLM-L6-v2`.
