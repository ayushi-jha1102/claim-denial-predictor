import React, { useState } from 'react';
import { api, clearCredentials, setCredentials } from '../api';
import type { AuthUser } from '../types';

interface Props {
  onSuccess: (user: AuthUser) => void;
}

export const LoginScreen: React.FC<Props> = ({ onSuccess }) => {
  const [username, setUsername] = useState('demo');
  const [password, setPassword] = useState('demo123');
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(false);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
    setLoading(true);
    try {
      setCredentials(username, password);
      const user = await api.me();
      onSuccess(user);
    } catch {
      clearCredentials();
      setError('Invalid credentials. Use demo / demo123.');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="login-wrapper">
      <div className="card login-card">
        <h1>Claim Denial Predictor</h1>
        <p className="muted">Phase 1 Pre-Submission Checker (Synthetic Data Only)</p>
        <form onSubmit={handleSubmit} className="stack">
          <label>
            Username
            <input
              type="text"
              value={username}
              onChange={(e) => setUsername(e.target.value)}
              required
            />
          </label>
          <label>
            Password
            <input
              type="password"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              required
            />
          </label>
          {error && <div className="alert error">{error}</div>}
          <button type="submit" className="btn primary" disabled={loading}>
            {loading ? 'Signing in...' : 'Sign In'}
          </button>
        </form>
        <p className="hint">Demo login: <code>demo</code> / <code>demo123</code></p>
      </div>
    </div>
  );
};
