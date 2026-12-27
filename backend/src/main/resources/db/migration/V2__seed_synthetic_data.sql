-- Demo login user (password is initialized on startup via BCryptPasswordEncoder)
INSERT INTO users (username, password_hash, role, display_name)
VALUES ('demo', 'SEED_DEMO_PASSWORD', 'ROLE_USER', 'Demo Reviewer');

-- Synthetic patients (no real patient data)
INSERT INTO patients (member_id, full_name, dob) VALUES
('MEM-9001', 'Jordan Avery', '1984-04-12'),
('MEM-9002', 'Taylor Quinn', '1979-09-23'),
('MEM-9003', 'Morgan Ellis', '1991-01-17'),
('MEM-9004', 'Casey Blair', '1968-11-05');

-- Synthetic coverage under made-up insurer AetherHealth Synthetic
INSERT INTO coverage (patient_id, insurer_name, plan_code, status, effective_from, effective_to) VALUES
(1, 'AetherHealth Synthetic', 'AETH-GOLD-01', 'ACTIVE', '2025-01-01', '2027-12-31'),
(2, 'AetherHealth Synthetic', 'AETH-SILVER-02', 'INACTIVE', '2024-01-01', '2025-12-31'),
(3, 'AetherHealth Synthetic', 'AETH-GOLD-01', 'ACTIVE', '2025-06-01', '2027-12-31'),
(4, 'AetherHealth Synthetic', 'AETH-BRONZE-03', 'ACTIVE', '2025-01-01', '2027-12-31');

-- Synthetic prior authorizations using invented procedure codes
INSERT INTO authorizations (patient_id, procedure_code, auth_number, status, valid_from, valid_to) VALUES
(1, 'SYN-2002', 'AUTH-SYN-1001', 'APPROVED', '2026-01-01', '2026-12-31'),
(1, 'SYN-5005', 'AUTH-SYN-1002', 'APPROVED', '2026-01-01', '2026-12-31'),
(4, 'SYN-5005', 'AUTH-SYN-1003', 'EXPIRED', '2025-01-01', '2025-12-31');

-- Synthetic initial claims demonstrating all 4 denial reasons + 1 clean claim
INSERT INTO claims (claim_number, patient_id, procedure_code, diagnosis_code, service_date, amount_cents, provider_npi, status, latest_score, latest_risk_level) VALUES
('CLM-SYN-0001', 1, 'SYN-2002', 'SDX-I20', '2026-10-15', 45000, 'NPI-SYN-1111', 'READY', 0, 'LOW'),
('CLM-SYN-0002', 2, 'SYN-1001', 'SDX-M17', '2026-10-18', 22000, 'NPI-SYN-1111', 'NEEDS_REVIEW', 40, 'HIGH'),
('CLM-SYN-0003', 3, 'SYN-3003', 'SDX-M54', '2026-10-20', 68000, 'NPI-SYN-2222', 'NEEDS_REVIEW', 35, 'MEDIUM'),
('CLM-SYN-0004', 1, 'SYN-1001', 'SDX-J06', '2026-10-22', 19500, 'NPI-SYN-1111', 'NEEDS_REVIEW', 30, 'MEDIUM'),
('CLM-SYN-0005', 1, 'SYN-2002', 'SDX-I20', '2026-10-15', 45000, 'NPI-SYN-1111', 'NEEDS_REVIEW', 35, 'MEDIUM');

-- Initial check history records
INSERT INTO check_history (claim_id, checked_at, risk_score, risk_level, passed, findings_json, checked_by) VALUES
(1, NOW() - INTERVAL '2 days', 0, 'LOW', TRUE, '[]', 'demo'),
(2, NOW() - INTERVAL '2 days', 40, 'HIGH', FALSE, '[{"ruleCode":"INACTIVE_COVERAGE","denialReason":"Inactive Coverage","severity":"ERROR","scoreImpact":40,"message":"Patient does not have ACTIVE AetherHealth Synthetic coverage on 2026-10-18.","field":"patientId"}]', 'demo'),
(3, NOW() - INTERVAL '1 day', 35, 'MEDIUM', FALSE, '[{"ruleCode":"MISSING_PRIOR_AUTH","denialReason":"Missing Prior Authorization","severity":"ERROR","scoreImpact":35,"message":"Procedure SYN-3003 requires an APPROVED prior authorization valid on 2026-10-20.","field":"procedureCode"}]', 'demo'),
(4, NOW() - INTERVAL '1 day', 30, 'MEDIUM', FALSE, '[{"ruleCode":"DIAGNOSIS_PROCEDURE_MISMATCH","denialReason":"Diagnosis and Procedure Mismatch","severity":"ERROR","scoreImpact":30,"message":"Diagnosis SDX-J06 is not compatible with procedure SYN-1001.","field":"diagnosisCode"}]', 'demo'),
(5, NOW() - INTERVAL '12 hours', 35, 'MEDIUM', FALSE, '[{"ruleCode":"DUPLICATE_CLAIM","denialReason":"Duplicate Claim","severity":"ERROR","scoreImpact":35,"message":"Duplicate claim detected matching CLM-SYN-0001 for same patient, procedure, service date, and provider.","field":"serviceDate"}]', 'demo');
