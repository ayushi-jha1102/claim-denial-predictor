import React, { useState } from 'react';
import type { Claim, ClaimRequest, Patient, ReferenceCodes } from '../types';

interface Props {
  initialClaim?: Claim | null;
  patients: Patient[];
  referenceCodes: ReferenceCodes | null;
  submitting: boolean;
  onSubmit: (data: ClaimRequest, existingId?: number) => void;
  onCancel: () => void;
}

export const ClaimForm: React.FC<Props> = ({
  initialClaim,
  patients,
  referenceCodes,
  submitting,
  onSubmit,
  onCancel,
}) => {
  const [patientId, setPatientId] = useState<number>(
    initialClaim?.patientId ?? patients[0]?.id ?? 1
  );
  const [procedureCode, setProcedureCode] = useState<string>(
    initialClaim?.procedureCode ?? referenceCodes?.procedures[0]?.code ?? 'SYN-1001'
  );
  const [diagnosisCode, setDiagnosisCode] = useState<string>(
    initialClaim?.diagnosisCode ?? referenceCodes?.diagnoses[0]?.code ?? 'SDX-M17'
  );
  const [serviceDate, setServiceDate] = useState<string>(
    initialClaim?.serviceDate ?? '2026-10-15'
  );
  const [amountDollars, setAmountDollars] = useState<string>(
    initialClaim ? (initialClaim.amountCents / 100).toFixed(2) : '250.00'
  );
  const [providerNpi, setProviderNpi] = useState<string>(
    initialClaim?.providerNpi ?? 'NPI-SYN-1111'
  );

  const selectedProc = referenceCodes?.procedures.find((p) => p.code === procedureCode);

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    const parsedCents = Math.max(100, Math.round(parseFloat(amountDollars || '0') * 100));
    onSubmit(
      {
        patientId,
        procedureCode,
        diagnosisCode,
        serviceDate,
        amountCents: parsedCents,
        providerNpi,
      },
      initialClaim?.id
    );
  };

  return (
    <div className="card">
      <div className="card-header">
        <div>
          <h2>{initialClaim ? `Edit Claim ${initialClaim.claimNumber}` : 'New Synthetic Claim'}</h2>
          <p className="muted">
            Insurer: {referenceCodes?.insurer ?? 'AetherHealth Synthetic'} — saving automatically runs all 4 denial rules.
          </p>
        </div>
        <button className="btn" onClick={onCancel}>
          Back to List
        </button>
      </div>

      <form onSubmit={handleSubmit} className="form-grid">
        <label>
          Synthetic Patient
          <select value={patientId} onChange={(e) => setPatientId(Number(e.target.value))}>
            {patients.map((p) => (
              <option key={p.id} value={p.id}>
                {p.fullName} ({p.memberId})
              </option>
            ))}
          </select>
        </label>

        <label>
          Service Date
          <input
            type="date"
            value={serviceDate}
            onChange={(e) => setServiceDate(e.target.value)}
            required
          />
        </label>

        <label>
          Procedure Code (Invented)
          <select value={procedureCode} onChange={(e) => setProcedureCode(e.target.value)}>
            {(referenceCodes?.procedures ?? []).map((proc) => (
              <option key={proc.code} value={proc.code}>
                {proc.code} — {proc.description} {proc.priorAuthRequired ? '(Prior Auth Req)' : ''}
              </option>
            ))}
          </select>
          {selectedProc && (
            <span className="sub">
              Compatible diagnoses: {selectedProc.compatibleDiagnoses.join(', ')}
            </span>
          )}
        </label>

        <label>
          Diagnosis Code (Synthetic)
          <select value={diagnosisCode} onChange={(e) => setDiagnosisCode(e.target.value)}>
            {(referenceCodes?.diagnoses ?? []).map((dx) => (
              <option key={dx.code} value={dx.code}>
                {dx.code} — {dx.description}
              </option>
            ))}
          </select>
        </label>

        <label>
          Claim Amount (USD)
          <input
            type="number"
            step="0.01"
            min="1"
            value={amountDollars}
            onChange={(e) => setAmountDollars(e.target.value)}
            required
          />
        </label>

        <label>
          Provider NPI (Synthetic)
          <input
            type="text"
            value={providerNpi}
            onChange={(e) => setProviderNpi(e.target.value)}
            required
          />
        </label>

        <div className="form-actions">
          <button type="button" className="btn" onClick={onCancel}>
            Cancel
          </button>
          <button type="submit" className="btn primary" disabled={submitting}>
            {submitting
              ? 'Checking Rules...'
              : initialClaim
                ? 'Save & Recheck Claim'
                : 'Create & Check Claim'}
          </button>
        </div>
      </form>
    </div>
  );
};
