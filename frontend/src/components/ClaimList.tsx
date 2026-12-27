import React from 'react';
import type { Claim } from '../types';

interface Props {
  claims: Claim[];
  loading: boolean;
  onNewClaim: () => void;
  onViewResults: (claimId: number) => void;
  onEditClaim: (claim: Claim) => void;
  onRecheckClaim: (claimId: number) => void;
}

export const ClaimList: React.FC<Props> = ({
  claims,
  loading,
  onNewClaim,
  onViewResults,
  onEditClaim,
  onRecheckClaim,
}) => {
  const formatAmount = (cents: number) => `$${(cents / 100).toFixed(2)}`;

  return (
    <div className="card">
      <div className="card-header">
        <div>
          <h2>Synthetic Claims</h2>
          <p className="muted">Pre-submission check queue for AetherHealth Synthetic</p>
        </div>
        <button className="btn primary" onClick={onNewClaim}>
          + New Claim
        </button>
      </div>

      {loading ? (
        <p className="muted">Loading claims...</p>
      ) : claims.length === 0 ? (
        <p className="muted">No claims yet. Create one to run pre-submission checks.</p>
      ) : (
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>Claim #</th>
                <th>Patient</th>
                <th>Procedure</th>
                <th>Diagnosis</th>
                <th>Service Date</th>
                <th>Amount</th>
                <th>Risk Score</th>
                <th>Status</th>
                <th>Actions</th>
              </tr>
            </thead>
            <tbody>
              {claims.map((claim) => (
                <tr key={claim.id}>
                  <td><strong>{claim.claimNumber}</strong></td>
                  <td>
                    {claim.patientName}
                    <div className="sub">{claim.memberId}</div>
                  </td>
                  <td><code>{claim.procedureCode}</code></td>
                  <td><code>{claim.diagnosisCode}</code></td>
                  <td>{claim.serviceDate}</td>
                  <td>{formatAmount(claim.amountCents)}</td>
                  <td>
                    <span className={`badge risk-${claim.latestRiskLevel.toLowerCase()}`}>
                      {claim.latestScore} ({claim.latestRiskLevel})
                    </span>
                  </td>
                  <td>
                    <span className={`badge status-${claim.status.toLowerCase()}`}>
                      {claim.status}
                    </span>
                  </td>
                  <td className="actions-cell">
                    <button className="btn small" onClick={() => onViewResults(claim.id)}>
                      Results
                    </button>
                    <button className="btn small" onClick={() => onEditClaim(claim)}>
                      Edit
                    </button>
                    <button className="btn small secondary" onClick={() => onRecheckClaim(claim.id)}>
                      Recheck
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
};
