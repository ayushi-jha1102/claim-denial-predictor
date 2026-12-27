CREATE TABLE users (
    id BIGSERIAL PRIMARY KEY,
    username VARCHAR(64) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    role VARCHAR(32) NOT NULL,
    display_name VARCHAR(120) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE patients (
    id BIGSERIAL PRIMARY KEY,
    member_id VARCHAR(32) NOT NULL UNIQUE,
    full_name VARCHAR(120) NOT NULL,
    dob DATE NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE coverage (
    id BIGSERIAL PRIMARY KEY,
    patient_id BIGINT NOT NULL REFERENCES patients(id) ON DELETE CASCADE,
    insurer_name VARCHAR(120) NOT NULL,
    plan_code VARCHAR(64) NOT NULL,
    status VARCHAR(32) NOT NULL,
    effective_from DATE NOT NULL,
    effective_to DATE
);

CREATE INDEX idx_coverage_patient ON coverage(patient_id);

CREATE TABLE authorizations (
    id BIGSERIAL PRIMARY KEY,
    patient_id BIGINT NOT NULL REFERENCES patients(id) ON DELETE CASCADE,
    procedure_code VARCHAR(32) NOT NULL,
    auth_number VARCHAR(64) NOT NULL UNIQUE,
    status VARCHAR(32) NOT NULL,
    valid_from DATE NOT NULL,
    valid_to DATE NOT NULL
);

CREATE INDEX idx_auth_patient_proc ON authorizations(patient_id, procedure_code);

CREATE TABLE claims (
    id BIGSERIAL PRIMARY KEY,
    claim_number VARCHAR(64) NOT NULL UNIQUE,
    patient_id BIGINT NOT NULL REFERENCES patients(id) ON DELETE RESTRICT,
    procedure_code VARCHAR(32) NOT NULL,
    diagnosis_code VARCHAR(32) NOT NULL,
    service_date DATE NOT NULL,
    amount_cents INTEGER NOT NULL,
    provider_npi VARCHAR(32) NOT NULL,
    status VARCHAR(32) NOT NULL,
    latest_score INTEGER NOT NULL DEFAULT 0,
    latest_risk_level VARCHAR(16) NOT NULL DEFAULT 'LOW',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_claims_patient_proc_date ON claims(patient_id, procedure_code, service_date);

CREATE TABLE check_history (
    id BIGSERIAL PRIMARY KEY,
    claim_id BIGINT NOT NULL REFERENCES claims(id) ON DELETE CASCADE,
    checked_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    risk_score INTEGER NOT NULL,
    risk_level VARCHAR(16) NOT NULL,
    passed BOOLEAN NOT NULL,
    findings_json TEXT NOT NULL,
    checked_by VARCHAR(64) NOT NULL
);

CREATE INDEX idx_check_history_claim ON check_history(claim_id, checked_at DESC);
