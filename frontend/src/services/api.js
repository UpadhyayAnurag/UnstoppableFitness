const RAW_API_BASE = (import.meta.env.VITE_API_BASE_URL || '').trim().replace(/\/+$/, '');
const API_BASE = RAW_API_BASE
  ? (RAW_API_BASE.endsWith('/api/v1') ? RAW_API_BASE : `${RAW_API_BASE}/api/v1`)
  : '/api/v1';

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
    async uploadUserImage(userId, file) {
      const formData = new FormData();
      formData.append('file', file);
      const headers = {};
      if (token) headers.Authorization = `Bearer ${token}`;
      const res = await fetch(`${API_BASE}/users/${userId}/image`, {
        method: 'POST',
        headers,
        body: formData,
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
        const err = new Error(data?.message || data?.detail || `Image upload failed (${res.status})`);
        err.status = res.status;
        throw err;
      }
      return data;
    },
    async fetchUserImageBlobUrl(userId, variant = 'thumbnail') {
      const headers = {};
      if (token) headers.Authorization = `Bearer ${token}`;
      const endpoint = variant === 'image' ? 'image' : 'thumbnail';
      const res = await fetch(`${API_BASE}/users/${userId}/${endpoint}`, {
        method: 'GET',
        headers,
      });
      if (res.status === 404) return null;
      if (res.status === 401 && onUnauthorized) {
        onUnauthorized();
        return null;
      }
      if (!res.ok) return null;
      const blob = await res.blob();
      return URL.createObjectURL(blob);
    },
    listPasswordResetRequests(status) {
      const q = status ? `?status=${encodeURIComponent(status)}` : '';
      return http(`/users/password-reset-requests${q}`, opts());
    },
    resolvePasswordResetRequest(requestId, temporaryPassword) {
      return http(`/users/password-reset-requests/${requestId}/reset`, opts('POST', { temporaryPassword }));
    },
    rejectPasswordResetRequest(requestId) {
      return http(`/users/password-reset-requests/${requestId}/reject`, opts('POST'));
    },
    resetUserPassword(userId, temporaryPassword) {
      return http(`/users/${userId}/reset-password`, opts('POST', { temporaryPassword }));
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

export async function forgotPassword(email, reason) {
  return http('/auth/forgot-password', {
    method: 'POST',
    body: { email, reason: reason || null },
  });
}

export async function changePassword({ token, currentPassword, newPassword, onUnauthorized }) {
  return http('/auth/change-password', {
    token,
    method: 'POST',
    body: { currentPassword, newPassword },
    onUnauthorized,
  });
}

export const formatMoney = (val) =>
  new Intl.NumberFormat('en-IN', { style: 'currency', currency: 'INR', maximumFractionDigits: 2 }).format(Number(val || 0));

export const roleMeta = {
  SUPER_ADMIN: { label: 'Super Admin', accent: '#111010', soft: '#ecebeb', badge: 'badge-super' },
  ADMIN: { label: 'Admin', accent: '#d5121f', soft: '#fdecee', badge: 'badge-info' },
  OPS: { label: 'Operations', accent: '#4d4949', soft: '#f0eeee', badge: 'badge-ops' },
  CLIENT: { label: 'Client', accent: '#e11d48', soft: '#fff1f2', badge: 'badge-expired' },
};
