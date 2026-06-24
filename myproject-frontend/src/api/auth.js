const BASE_URL = import.meta.env.VITE_API_URL || 'http://localhost:8080';

let _encoded = sessionStorage.getItem('auth_encoded') || null;
let _currentUser = (() => {
  try {
    return JSON.parse(sessionStorage.getItem('auth_user') || 'null');
  } catch {
    sessionStorage.removeItem('auth_user');
    return null;
  }
})();

export function clearCredentials() {
  _encoded = null;
  _currentUser = null;
  sessionStorage.removeItem('auth_encoded');
  sessionStorage.removeItem('auth_user');
}

export function isAuthenticated() {
  return _encoded !== null;
}

export function getCurrentUser() {
  return _currentUser;
}

export async function authFetch(path, options = {}) {
  if (!_encoded) throw new Error('Not authenticated');
  return fetch(`${BASE_URL}${path}`, {
    ...options,
    headers: {
      ...options.headers,
      Authorization: `Basic ${_encoded}`,
    },
  });
}

export async function register(username, email, password) {
  const res = await fetch(`${BASE_URL}/api/auth/register`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ username, email, password }),
  });
  if (!res.ok) {
    const body = await res.json().catch(() => null);
    throw new Error(body?.detail ?? 'Registration failed');
  }
  return res.json();
}

export async function fetchMe() {
  const res = await authFetch('/api/auth/me');
  if (res.status === 401) {
    clearCredentials();
    throw new Error('Session expired. Please log in again.');
  }
  if (!res.ok) throw new Error('Failed to fetch user data');
  const user = await res.json();
  _currentUser = user;
  sessionStorage.setItem('auth_user', JSON.stringify(user));
  return user;
}

export async function login(username, password) {
  const encoded = btoa(`${username}:${password}`);
  const res = await fetch(`${BASE_URL}/api/auth/me`, {
    headers: { Authorization: `Basic ${encoded}` },
  });
  if (!res.ok) throw new Error('Invalid credentials');
  const user = await res.json();
  _encoded = encoded;
  _currentUser = user;
  sessionStorage.setItem('auth_encoded', _encoded);
  sessionStorage.setItem('auth_user', JSON.stringify(_currentUser));
  return user;
}
