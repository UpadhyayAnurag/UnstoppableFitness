const API_BASE = '/api/v1';

async function http(path, { token, method = 'GET', body, onUnauthorized } = {}) {
  const headers = {};
  if (token) headers.Authorization = `Bearer ${token}`;
  if (body !== undefined) headers['Content-Type'] = 'application/json';

  const res = await fetch(`${API_BASE}${path}`, {
    method,
    headers,
    body: body !== undefined ? JSON.stringify(body) : undefined,
  });

  if (res.status === 401 && onUnauthorized) {
    onUnauthorized();
  }

  const text = await res.text();
  let data = null;
  try {
    data = text ? JSON.parse(text) : null;
  } catch {
    data = { message: text || 'Unexpected response' };
  }

  if (!res.ok) {
    const err = new Error(data?.message || data?.detail || `Request failed (${res.status})`);
    err.status = res.status;
    throw err;
  }
  return data;
}

export function createApi({ token, onUnauthorized }) {
  const opts = (method = 'GET', body) => ({ token, method, body, onUnauthorized });

  return {
    listUsers(role) {
      const q = role ? `?role=${encodeURIComponent(role)}` : '';
      return http(`/users${q}`, opts());
    },
    createUser(kind, payload) {
      return http(`/users/${kind}`, opts('POST', payload));
    },
    disableUser(userId) {
      return http(`/users/${userId}/disable`, opts('PATCH'));
    },
    enableUser(userId) {
      return http(`/users/${userId}/enable`, opts('PATCH'));
    },
    listPlans() {
      return http('/plans', opts());
    },
    createPlan(payload) {
      return http('/plans', opts('POST', payload));
    },
    setDiscount(planId, payload) {
      return http(`/plans/${planId}/discount`, opts('PUT', payload));
    },
    retirePlan(planId) {
      return http(`/plans/${planId}/retire`, opts('POST'));
    },
    activateSubscription(payload) {
      return http('/subscriptions/activate', opts('POST', payload));
    },
    renewSubscription(payload) {
      return http('/subscriptions/renew', opts('POST', payload));
    },
    listExpirable() {
      return http('/subscriptions/expirable', opts());
    },
    listPaused() {
      return http('/subscriptions/paused', opts());
    },
    pauseSubscription(subId, days) {
      return http(`/subscriptions/${subId}/pause`, opts('POST', { days }));
    },
    expireSubscription(subId) {
      return http(`/subscriptions/${subId}/expire`, opts('POST'));
    },
    clientSubscriptions(clientId) {
      return http(`/clients/${clientId}/subscriptions`, opts());
    },
    clientPayments(clientId, page = 0, size = 20) {
      return http(`/clients/${clientId}/payments?page=${page}&size=${size}`, opts());
    },
    latePayments(from, to) {
      return http(`/payments/late?from=${encodeURIComponent(from)}&to=${encodeURIComponent(to)}`, opts());
    },
  };
}

function parseJwtExpMs(token) {
  try {
    const payload = token.split('.')[1];
    if (!payload) return null;
    const base64 = payload.replace(/-/g, '+').replace(/_/g, '/');
    const json = JSON.parse(atob(base64));
    return typeof json.exp === 'number' ? json.exp * 1000 : null;
  } catch {
    return null;
  }
}

export async function login(email, password) {
  const res = await http('/auth/login', {
    method: 'POST',
    body: { email, password },
  });
  if (!res?.token || !res?.user) {
    throw new Error('Login response is missing token or user profile.');
  }

  let expiresAt = null;
  if (typeof res.expiresAt === 'number' && typeof res.timestamp === 'number') {
    // Adjust for any clock skew between server and browser
    expiresAt = Date.now() + Math.max(0, res.expiresAt - res.timestamp);
  } else {
    expiresAt = typeof res.expiresAt === 'number' ? res.expiresAt : parseJwtExpMs(res.token);
  }

  return { token: res.token, user: res.user, expiresAt };
}

export const formatMoney = (val) =>
  new Intl.NumberFormat('en-IN', { style: 'currency', currency: 'INR', maximumFractionDigits: 2 }).format(Number(val || 0));

export const roleMeta = {
  SUPER_ADMIN: { label: 'Super Admin', accent: '#7c3aed', soft: '#f5f3ff', badge: 'badge-super' },
  ADMIN: { label: 'Admin', accent: '#4f46e5', soft: '#eef2ff', badge: 'badge-info' },
  OPS: { label: 'Operations', accent: '#0d9488', soft: '#f0fdfa', badge: 'badge-ops' },
  CLIENT: { label: 'Client', accent: '#e11d48', soft: '#fff1f2', badge: 'badge-expired' },
};
