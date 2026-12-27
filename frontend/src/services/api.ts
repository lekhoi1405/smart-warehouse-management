const API_BASE_URL = (import.meta.env.VITE_API_BASE_URL ?? '/api').replace(/\/$/, '');
const TOKEN_KEY = 'smart_wms_access_token';

type ApiEnvelope<T> = { data: T; message?: string; statusCode?: number };

let accessToken = localStorage.getItem(TOKEN_KEY);

export function setAccessToken(token: string | null) {
  accessToken = token;
  if (token) localStorage.setItem(TOKEN_KEY, token);
  else localStorage.removeItem(TOKEN_KEY);
}

export function getAccessToken() {
  return accessToken;
}

async function request<T>(path: string, init: RequestInit = {}, retry = true): Promise<T> {
  const headers = new Headers(init.headers);
  if (init.body && !headers.has('Content-Type')) headers.set('Content-Type', 'application/json');
  if (accessToken) headers.set('Authorization', `Bearer ${accessToken}`);
  const response = await fetch(`${API_BASE_URL}${path}`, { ...init, headers, credentials: 'include' });

  if (response.status === 401 && retry && path !== '/auth/login' && path !== '/auth/refresh') {
    try {
      const refreshed = await request<{ accessToken: string }>('/auth/refresh', { method: 'POST' }, false);
      setAccessToken(refreshed.accessToken);
      return request<T>(path, init, false);
    } catch {
      setAccessToken(null);
    }
  }

  if (!response.ok) {
    const body = await response.json().catch(() => null);
    const message = body?.message ?? body?.error ?? `Yêu cầu thất bại (${response.status})`;
    throw new Error(message);
  }
  if (response.status === 204) return undefined as T;
  const contentType = response.headers.get('content-type') ?? '';
  if (contentType.includes('application/json')) {
    const body = await response.json() as ApiEnvelope<T> | T;
    return body && typeof body === 'object' && 'data' in body ? (body as ApiEnvelope<T>).data : body as T;
  }
  return await response.blob() as T;
}

const json = (method: string, body?: unknown): RequestInit => ({
  method,
  ...(body === undefined ? {} : { body: JSON.stringify(body) }),
});

export const api = {
  get: <T>(path: string) => request<T>(path),
  post: <T>(path: string, body?: unknown) => request<T>(path, json('POST', body)),
  put: <T>(path: string, body?: unknown) => request<T>(path, json('PUT', body)),
  delete: <T>(path: string) => request<T>(path, json('DELETE')),
  download: async (path: string, retry = true): Promise<Blob> => {
    const headers = new Headers();
    if (accessToken) headers.set('Authorization', `Bearer ${accessToken}`);
    const response = await fetch(`${API_BASE_URL}${path}`, { headers, credentials: 'include' });
    if (response.status === 401 && retry) {
      const refreshed = await request<{ accessToken: string }>('/auth/refresh', { method: 'POST' }, false);
      setAccessToken(refreshed.accessToken);
      return api.download(path, false);
    }
    if (!response.ok) {
      const body = await response.json().catch(() => null);
      throw new Error(body?.message ?? `Không tải được báo cáo (${response.status})`);
    }
    return response.blob();
  },
};

export function paginationItems<T>(payload: { result?: T[] } | T[] | null | undefined): T[] {
  if (Array.isArray(payload)) return payload;
  return payload?.result ?? [];
}
