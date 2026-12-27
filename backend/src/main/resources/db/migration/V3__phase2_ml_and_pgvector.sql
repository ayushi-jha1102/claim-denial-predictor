CREATE EXTENSION IF NOT EXISTS vector;

CREATE TABLE IF NOT EXISTS policy_chunks (
    policy_id VARCHAR(32) PRIMARY KEY,
    title VARCHAR(160) NOT NULL,
    category VARCHAR(64) NOT NULL,
    content TEXT NOT NULL,
    embedding vector(384) NOT NULL
);

ALTER TABLE claims
    ADD COLUMN IF NOT EXISTS ml_analysis_json TEXT;

ALTER TABLE check_history
    ADD COLUMN IF NOT EXISTS ml_analysis_json TEXT;
