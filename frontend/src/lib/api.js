/* Shared Spendee client utilities (CSRF-aware fetch, formatting, dates) */

let cachedCsrf = null;
let csrfInFlight = null;

function readMetaCsrf() {
  const tokenMeta = document.querySelector('meta[name="_csrf"]');
  const headerMeta = document.querySelector('meta[name="_csrf_header"]');
  if (tokenMeta?.content && headerMeta?.content) {
    return {
      token: tokenMeta.content,
      headerName: headerMeta.content,
      parameterName: '_csrf',
    };
  }
  return null;
}

export function clearCsrfToken() {
  cachedCsrf = null;
  csrfInFlight = null;
}

export async function fetchCsrfToken(force = false) {
  if (!force) {
    const fromMeta = readMetaCsrf();
    if (fromMeta) return fromMeta;
    if (cachedCsrf) return cachedCsrf;
  }
  if (!force && csrfInFlight) {
    return csrfInFlight;
  }
  csrfInFlight = fetch('/api/auth/csrf', {
    method: 'GET',
    credentials: 'include',
    headers: { Accept: 'application/json' },
  })
    .then(async (res) => {
      if (!res.ok) return null;
      const data = await res.json().catch(() => null);
      if (data?.token && data?.headerName) {
        cachedCsrf = {
          token: data.token,
          headerName: data.headerName,
          parameterName: data.parameterName || '_csrf',
        };
        return cachedCsrf;
      }
      return null;
    })
    .catch(() => null)
    .finally(() => {
      csrfInFlight = null;
    });
  return csrfInFlight;
}

export function getCsrfHeaders() {
  const csrf = readMetaCsrf() || cachedCsrf;
  return csrf ? { [csrf.headerName]: csrf.token } : {};
}

export function getCsrfToken() {
  const csrf = readMetaCsrf() || cachedCsrf;
  return csrf?.token || '';
}

function isMutatingMethod(method) {
  const m = String(method || 'GET').toUpperCase();
  return m !== 'GET' && m !== 'HEAD' && m !== 'OPTIONS' && m !== 'TRACE';
}

export async function apiFetch(url, options = {}) {
  const opts = { credentials: 'include', ...options };
  let csrfHeaders = getCsrfHeaders();
  if (isMutatingMethod(opts.method) && Object.keys(csrfHeaders).length === 0) {
    const fetched = await fetchCsrfToken();
    if (fetched) {
      csrfHeaders = { [fetched.headerName]: fetched.token };
    }
  }
  const headers = {
    Accept: 'application/json',
    ...csrfHeaders,
    ...(opts.headers || {}),
  };
  if (opts.body && !(opts.body instanceof FormData) && !(opts.body instanceof URLSearchParams) && !headers['Content-Type']) {
    headers['Content-Type'] = 'application/json';
  }
  opts.headers = headers;

  const res = await fetch(url, opts);
  if (res.status === 204) {
    return null;
  }
  const contentType = res.headers.get('content-type') || '';
  const isJson = contentType.includes('application/json');
  const payload = isJson ? await res.json().catch(() => null) : await res.text().catch(() => '');

  if (!res.ok) {
    const msg = payload && payload.message ? payload.message : `Request failed (${res.status})`;
    const err = new Error(msg);
    err.status = res.status;
    err.payload = payload;
    throw err;
  }
  return payload;
}

export async function postForm(url, fields) {
  const csrf = (await fetchCsrfToken()) || readMetaCsrf() || cachedCsrf;
  const params = new URLSearchParams();
  Object.entries(fields).forEach(([k, v]) => {
    if (v !== undefined && v !== null) params.append(k, String(v));
  });
  const paramName = csrf?.parameterName || '_csrf';
  if (csrf?.token && !params.has(paramName)) {
    params.append(paramName, csrf.token);
  }
  const headers = {
    'Content-Type': 'application/x-www-form-urlencoded;charset=UTF-8',
    ...(csrf ? { [csrf.headerName]: csrf.token } : {}),
  };
  return fetch(url, {
    method: 'POST',
    credentials: 'include',
    headers,
    body: params,
  });
}

export function formatMoney(val, symbol = '₹') {
  const num = Number(val || 0);
  const absStr = Math.abs(num).toLocaleString('en-IN', {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  });
  return (num < 0 ? '-' : '') + symbol + absStr;
}

export function formatDecimal(val, digits = 2) {
  return Number(val || 0).toFixed(digits);
}

export function todayIso() {
  return new Date().toISOString().split('T')[0];
}

export function currentMonthStr() {
  const now = new Date();
  const y = now.getFullYear();
  const m = String(now.getMonth() + 1).padStart(2, '0');
  return `${y}-${m}`;
}

export function formatLongDate(date = new Date()) {
  return date.toLocaleDateString('en-IN', {
    weekday: 'long',
    year: 'numeric',
    month: 'long',
    day: 'numeric',
  });
}

export const PAYMENT_METHODS = [
  { value: 'CASH', label: 'Cash' },
  { value: 'UPI', label: 'UPI' },
  { value: 'DEBIT_CARD', label: 'Debit Card' },
  { value: 'CREDIT_CARD', label: 'Credit Card' },
  { value: 'BANK_TRANSFER', label: 'Bank Transfer' },
];

export const CURRENCY_OPTIONS = [
  'USD ($)',
  'EUR (€)',
  'GBP (£)',
  'INR (₹)',
  'JPY (¥)',
  'Other',
];

export const GOAL_OPTIONS = [
  'Emergency Fund',
  'Retirement',
  'Vacation',
  'Home Purchase',
  'Debt Repayment',
  'Other',
];
