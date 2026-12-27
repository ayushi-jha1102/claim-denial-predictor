import React from 'react';
import type { Claim } from '../types';

interface Props {
  claim: Claim;
  onEdit: (claim: Claim) => void;
  onRecheck: (claimId: number) => void;
  onBack: () => void;
}

export const ClaimResults: React.FC<Props> = ({ claim, onEdit, onRecheck, onBack }) => {
  const passed = claim.latestFindings.length === 0;

  return (
    <div className="stack-lg">
      <div className="card">
        <div className="card-header">
          <div>
            <h2>Results: {claim.claimNumber}</h2>
            <p className="muted">
              {claim.patientName} ({claim.memberId}) • Procedure <code>{claim.procedureCode}</code> • Diagnosis{' '}
              <code>{claim.diagnosisCode}</code> • Service Date {claim.serviceDate}
            </p>
          </div>
          <div className="actions-cell">
            <button className="btn" onClick={onBack}>Back to List</button>
            <button className="btn" onClick={() => onEdit(claim)}>Edit Claim</button>
            <button className="btn primary" onClick={() => onRecheck(claim.id)}>Recheck Claim</button>
          </div>
        </div>

        <div className={`banner ${passed ? 'pass' : 'fail'}`}>
          <div>
            <strong>{passed ? 'READY FOR SUBMISSION (0 errors)' : 'DENIAL RISK DETECTED'}</strong>
            <div className="sub">
              Status: {claim.status} • Risk Score: {claim.latestScore}/100 ({claim.latestRiskLevel})
            </div>
          </div>
          <span className={`badge risk-${claim.latestRiskLevel.toLowerCase()}`}>
            Score {claim.latestScore}
          </span>
        </div>

        <h3>Rule Findings</h3>
        {passed ? (
          <p className="muted">All 4 pre-submission rules passed with no errors.</p>
        ) : (
          <div className="findings-list">
            {claim.latestFindings.map((f, idx) => (
              <div key={`${f.ruleCode}-${idx}`} className="finding-item">
                <div className="finding-top">
                  <strong>{f.denialReason}</strong>
                  <span className="badge risk-high">+{f.scoreImpact} pts</span>
                </div>
                <p>{f.message}</p>
                <div className="sub">
                  Rule: <code>{f.ruleCode}</code> • Field: <code>{f.field}</code>
                </div>
              </div>
            ))}
          </div>
        )}
      </div>

      <div className="card">
        <h3>Check History ({claim.checkHistory.length})</h3>
        {claim.checkHistory.length === 0 ? (
          <p className="muted">No check history recorded yet.</p>
        ) : (
          <div className="history-list">
            {claim.checkHistory.map((item) => (
              <div key={item.id} className="history-item">
                <div className="history-top">
                  <span>
                    <strong>{new Date(item.checkedAt).toLocaleString()}</strong> — checked by{' '}
                    <code>{item.checkedBy}</code>
                  </span>
                  <span className={`badge risk-${item.riskLevel.toLowerCase()}`}>
                    {item.passed ? 'PASSED' : `FAILED (${item.riskScore})`}
                  </span>
                </div>
                {item.findings.length > 0 && (
                  <ul className="history-findings">
                    {item.findings.map((f, i) => (
                      <li key={i}>
                        <strong>{f.denialReason}:</strong> {f.message}
                      </li>
                    ))}
                  </ul>
                )}
              </div>
            ))}
          </div>
        )}
      </div>
    </div>
  );
};
