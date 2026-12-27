import type { AuthUser, Claim, ClaimRequest, Patient, ReferenceCodes } from './types';

const API_BASE = import.meta.env.VITE_API_BASE ?? '';

let authHeader: string | null = sessionStorage.getItem('cdp_auth');

export function setCredentials(username: string, password: string): string {
  const token = 'Basic ' + btoa(`${username}:${password}`);
  authHeader = token;
  sessionStorage.setItem('cdp_auth', token);
  return token;
}

export function clearCredentials(): void {
  authHeader = null;
  sessionStorage.removeItem('cdp_auth');
}

export function hasStoredCredentials(): boolean {
  return Boolean(authHeader);
}

async function request<T>(path: string, options: RequestInit = {}): Promise<T> {
  const headers: Record<string, string> = {
    'Content-Type': 'application/json',
    ...(options.headers as Record<string, string> | undefined),
  };
  if (authHeader) {
    headers['Authorization'] = authHeader;
  }

  const res = await fetch(`${API_BASE}${path}`, {
    ...options,
    headers,
  });

  if (!res.ok) {
    const text = await res.text();
    throw new Error(text || `Request failed with status ${res.status}`);
  }
  return res.json() as Promise<T>;
}

export const api = {
  me: () => request<AuthUser>('/api/auth/me'),
  listPatients: () => request<Patient[]>('/api/patients'),
  getReferenceCodes: () => request<ReferenceCodes>('/api/reference/codes'),
  listClaims: () => request<Claim[]>('/api/claims'),
  getClaim: (id: number) => request<Claim>(`/api/claims/${id}`),
  createClaim: (body: ClaimRequest) =>
    request<Claim>('/api/claims', { method: 'POST', body: JSON.stringify(body) }),
  updateClaim: (id: number, body: ClaimRequest) =>
    request<Claim>(`/api/claims/${id}`, { method: 'PUT', body: JSON.stringify(body) }),
  recheckClaim: (id: number) =>
    request<Claim>(`/api/claims/${id}/recheck`, { method: 'POST' }),
};
