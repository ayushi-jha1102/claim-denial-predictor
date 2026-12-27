import React, { useEffect, useState } from 'react';
import { api } from '../api';
import type { Claim, MlAnalysis } from '../types';

interface Props {
  claim: Claim;
  onEdit: (claim: Claim) => void;
  onRecheck: (claimId: number) => void;
  onClaimRefreshed?: (claim: Claim) => void;
  onBack: () => void;
}

function explanationBadgeLabel(mode: string): string {
  switch (mode) {
    case 'LIVE':
      return 'Live LLM';
    case 'MOCK':
      return 'Mock LLM Mode';
    case 'FALLBACK':
      return 'LLM Fallback';
    case 'ML_UNAVAILABLE':
      return 'ML Unavailable';
    case 'NOT_FLAGGED':
      return 'Not Flagged';
    default:
      return mode;
  }
}

const MlAnalysisCard: React.FC<{
  ml?: MlAnalysis | null;
  scoringStatus?: string;
  pollTimedOut?: boolean;
  onRefresh?: () => void;
}> = ({ ml, scoringStatus, pollTimedOut, onRefresh }) => {
  if (scoringStatus === 'PENDING') {
    return (
      <div className="card">
        <div className="card-header">
          <div>
            <h3>Phase 3 Async ML &amp; Policy RAG Analysis</h3>
            <p className="muted">
              Phase 1 rule results above are already available. Waiting for Kafka consumer to complete ML scoring...
            </p>
          </div>
          <span className="badge status-needs_review">PENDING (Kafka)</span>
        </div>
        {pollTimedOut ? (
          <div className="alert warning">
            Scoring is still pending in the async queue.{' '}
            {onRefresh && (
              <button className="btn small" onClick={onRefresh}>
                Refresh Status
              </button>
            )}
          </div>
        ) : (
          <p className="muted">Polling for <code>claim.scoring.completed</code> result every 2s...</p>
        )}
      </div>
    );
  }

  if (!ml) {
    return (
      <div className="card">
        <h3>Phase 3 Async ML &amp; Policy RAG Analysis</h3>
        <p className="muted">
          No ML analysis recorded yet for this claim. Click <strong>Recheck Claim</strong> to publish a scoring request to Kafka.
        </p>
      </div>
    );
  }

  if (!ml.available) {
    return (
      <div className="card">
        <div className="card-header">
          <div>
            <h3>Phase 2 ML &amp; Policy RAG Analysis</h3>
            <p className="muted">Phase 1 rule results above remain active.</p>
          </div>
          <span className="badge status-needs_review">ML Fallback</span>
        </div>
        <div className="alert warning">
          <strong>ML service unavailable:</strong> {ml.fallbackReason || 'Unable to reach /ml-service.'}
        </div>
      </div>
    );
  }

  const mlRiskClass = (ml.riskLevel || 'LOW').toLowerCase();

  return (
    <div className="card">
      <div className="card-header">
        <div>
          <h3>Phase 2 ML &amp; Policy RAG Analysis</h3>
          <p className="muted">
            XGBoost pre-submission model • Vector store: <code>{ml.vectorStoreBackend || 'pgvector'}</code>
          </p>
        </div>
        <span className={`badge risk-${mlRiskClass}`}>
          ML Score {ml.riskScore}/100 ({ml.riskLevel})
        </span>
      </div>

      <div className="ml-metrics-grid">
        <div className="metric-box">
          <div className="sub">Denial Probability</div>
          <strong>{ml.probability !== null ? `${(ml.probability * 100).toFixed(1)}%` : '—'}</strong>
        </div>
        <div className="metric-box">
          <div className="sub">Val-Tuned Threshold</div>
          <strong>{ml.threshold !== null ? `${(ml.threshold * 100).toFixed(1)}%` : '—'}</strong>
        </div>
        <div className="metric-box">
          <div className="sub">ML Decision</div>
          <strong>{ml.flagged ? 'FLAGGED' : 'CLEAR'}</strong>
        </div>
        {ml.modelMetrics && (
          <div className="metric-box">
            <div className="sub">Held-Out Test ({ml.modelMetrics.test_size} claims)</div>
            <strong>
              Recall {(ml.modelMetrics.test_recall * 100).toFixed(1)}% • Prec{' '}
              {(ml.modelMetrics.test_precision * 100).toFixed(1)}%
            </strong>
          </div>
        )}
      </div>

      {ml.topShapFactors.length > 0 && (
        <div className="ml-section">
          <h4>Top SHAP Feature Drivers</h4>
          <div className="shap-list">
            {ml.topShapFactors.map((factor) => {
              const increases = factor.direction === 'INCREASES_RISK';
              return (
                <div key={factor.feature} className="shap-item">
                  <div>
                    <strong>{factor.displayName}</strong>{' '}
                    <span className="sub">
                      (value: <code>{factor.featureValue}</code>)
                    </span>
                  </div>
                  <span className={`badge ${increases ? 'risk-high' : 'risk-low'}`}>
                    {increases ? '+' : ''}
                    {factor.shapValue.toFixed(3)} ({increases ? 'Increases Risk' : 'Decreases Risk'})
                  </span>
                </div>
              );
            })}
          </div>
        </div>
      )}

      <div className="ml-section">
        <div className="finding-top">
          <h4>Policy Explanation</h4>
          <span
            className={`badge ${
              ml.explanationMode === 'LIVE'
                ? 'risk-low'
                : ml.explanationMode === 'MOCK' || ml.explanationMode === 'FALLBACK'
                ? 'status-needs_review'
                : 'pill-badge'
            }`}
          >
            {explanationBadgeLabel(ml.explanationMode)}
          </span>
        </div>
        {ml.explanation ? (
          <div className="explanation-box">{ml.explanation}</div>
        ) : (
          <p className="muted">Claim was not flagged by rules or ML threshold; no policy explanation required.</p>
        )}
      </div>

      {ml.policyCitations.length > 0 && (
        <div className="ml-section">
          <h4>Retrieved Payer Policy Citations</h4>
          <div className="findings-list">
            {ml.policyCitations.map((c) => (
              <div key={c.policyId} className="finding-item">
                <div className="finding-top">
                  <strong>
                    [{c.policyId}] {c.title}
                  </strong>
                  <span className="sub">Similarity {(c.similarity * 100).toFixed(1)}%</span>
                </div>
                <p>{c.content}</p>
                <div className="sub">Category: <code>{c.category}</code></div>
              </div>
            ))}
          </div>
        </div>
      )}
    </div>
  );
};

export const ClaimResults: React.FC<Props> = ({ claim, onEdit, onRecheck, onClaimRefreshed, onBack }) => {
  const passed = claim.latestFindings.length === 0;
  const [pollTimedOut, setPollTimedOut] = useState(false);

  const refreshClaim = async () => {
    try {
      const updated = await api.getClaim(claim.id);
      onClaimRefreshed?.(updated);
    } catch {
      // ignore transient polling error
    }
  };

  useEffect(() => {
    setPollTimedOut(false);
    if (claim.scoringStatus !== 'PENDING') {
      return;
    }

    let attempts = 0;
    const maxAttempts = 15;
    const timer = window.setInterval(async () => {
      attempts += 1;
      try {
        const updated = await api.getClaim(claim.id);
        if (updated.scoringStatus !== 'PENDING') {
          window.clearInterval(timer);
          onClaimRefreshed?.(updated);
          return;
        }
      } catch {
        // continue polling until cap
      }
      if (attempts >= maxAttempts) {
        window.clearInterval(timer);
        setPollTimedOut(true);
      }
    }, 2000);

    return () => window.clearInterval(timer);
  }, [claim.id, claim.scoringStatus]);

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
            <strong>{passed ? 'READY FOR SUBMISSION (0 rule errors)' : 'DENIAL RISK DETECTED'}</strong>
            <div className="sub">
              Status: {claim.status} • Rule Score: {claim.latestScore}/100 ({claim.latestRiskLevel})
            </div>
          </div>
          <span className={`badge risk-${claim.latestRiskLevel.toLowerCase()}`}>
            Rule Score {claim.latestScore}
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

      <MlAnalysisCard
        ml={claim.mlAnalysis}
        scoringStatus={claim.scoringStatus}
        pollTimedOut={pollTimedOut}
        onRefresh={refreshClaim}
      />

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
