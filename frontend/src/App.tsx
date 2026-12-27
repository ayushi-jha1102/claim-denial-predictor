import React, { useEffect, useState } from 'react';
import { api, clearCredentials, hasStoredCredentials } from './api';
import { ClaimForm } from './components/ClaimForm';
import { ClaimList } from './components/ClaimList';
import { ClaimResults } from './components/ClaimResults';
import { LoginScreen } from './components/LoginScreen';
import type { AuthUser, Claim, ClaimRequest, Patient, ReferenceCodes } from './types';

type Screen =
  | { name: 'list' }
  | { name: 'form'; claim?: Claim | null }
  | { name: 'results'; claim: Claim };

export const App: React.FC = () => {
  const [user, setUser] = useState<AuthUser | null>(null);
  const [screen, setScreen] = useState<Screen>({ name: 'list' });
  const [claims, setClaims] = useState<Claim[]>([]);
  const [patients, setPatients] = useState<Patient[]>([]);
  const [referenceCodes, setReferenceCodes] = useState<ReferenceCodes | null>(null);
  const [loading, setLoading] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const loadInitialData = async () => {
    setLoading(true);
    setError(null);
    try {
      const [claimsData, patientsData, codesData] = await Promise.all([
        api.listClaims(),
        api.listPatients(),
        api.getReferenceCodes(),
      ]);
      setClaims(claimsData);
      setPatients(patientsData);
      setReferenceCodes(codesData);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load data');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    if (hasStoredCredentials()) {
      api.me()
        .then((u) => {
          setUser(u);
          loadInitialData();
        })
        .catch(() => clearCredentials());
    }
  }, []);

  const handleLoginSuccess = (loggedInUser: AuthUser) => {
    setUser(loggedInUser);
    loadInitialData();
  };

  const handleLogout = () => {
    clearCredentials();
    setUser(null);
    setClaims([]);
    setScreen({ name: 'list' });
  };

  const handleViewResults = async (claimId: number) => {
    setError(null);
    try {
      const detail = await api.getClaim(claimId);
      setScreen({ name: 'results', claim: detail });
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load claim results');
    }
  };

  const handleSubmitForm = async (data: ClaimRequest, existingId?: number) => {
    setSubmitting(true);
    setError(null);
    try {
      const updated = existingId
        ? await api.updateClaim(existingId, data)
        : await api.createClaim(data);
      const refreshed = await api.listClaims();
      setClaims(refreshed);
      setScreen({ name: 'results', claim: updated });
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to save claim');
    } finally {
      setSubmitting(false);
    }
  };

  const handleRecheck = async (claimId: number) => {
    setError(null);
    try {
      const updated = await api.recheckClaim(claimId);
      const refreshed = await api.listClaims();
      setClaims(refreshed);
      setScreen({ name: 'results', claim: updated });
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to recheck claim');
    }
  };

  if (!user) {
    return <LoginScreen onSuccess={handleLoginSuccess} />;
  }

  return (
    <div className="app-shell">
      <header className="topbar">
        <div className="topbar-left" onClick={() => setScreen({ name: 'list' })} role="button" tabIndex={0}>
          <strong>Claim Denial Predictor</strong>
          <span className="pill">Phase 3 • Synthetic + Kafka ML</span>
        </div>
        <div className="topbar-right">
          <span className="muted">Signed in as {user.displayName}</span>
          <button className="btn small" onClick={handleLogout}>Sign Out</button>
        </div>
      </header>

      <main className="container">
        {error && <div className="alert error">{error}</div>}

        {screen.name === 'list' && (
          <ClaimList
            claims={claims}
            loading={loading}
            onNewClaim={() => setScreen({ name: 'form', claim: null })}
            onViewResults={handleViewResults}
            onEditClaim={(claim) => setScreen({ name: 'form', claim })}
            onRecheckClaim={handleRecheck}
          />
        )}

        {screen.name === 'form' && (
          <ClaimForm
            initialClaim={screen.claim}
            patients={patients}
            referenceCodes={referenceCodes}
            submitting={submitting}
            onSubmit={handleSubmitForm}
            onCancel={() => setScreen({ name: 'list' })}
          />
        )}

        {screen.name === 'results' && (
          <ClaimResults
            claim={screen.claim}
            onEdit={(claim) => setScreen({ name: 'form', claim })}
            onRecheck={handleRecheck}
            onClaimRefreshed={(updated) => setScreen({ name: 'results', claim: updated })}
            onBack={() => setScreen({ name: 'list' })}
          />
        )}
      </main>
    </div>
  );
};

export default App;
