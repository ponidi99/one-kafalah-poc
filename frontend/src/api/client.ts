import axios, { AxiosError } from 'axios';
import { readSession } from '../auth/session';

// Selalu path relatif: /api/<layanan>/... (Vite proxy di dev, nginx di cluster).
export const http = axios.create({ baseURL: '/api', timeout: 30000 });

export function newCorrelationId(): string {
  if (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function') return crypto.randomUUID();
  return 'xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx'.replace(/[xy]/g, (c) => {
    const r = (Math.random() * 16) | 0;
    return (c === 'x' ? r : (r & 0x3) | 0x8).toString(16);
  });
}

http.interceptors.request.use((config) => {
  const s = readSession();
  // Header eksplisit (mis. hitung tugas per pengguna di halaman masuk) tidak ditimpa sesi aktif.
  if (s && !config.headers.has('X-User')) {
    config.headers.set('X-User', s.user);
    config.headers.set('X-Roles', s.roles.join(','));
  }
  if (!config.headers.has('X-Correlation-Id')) config.headers.set('X-Correlation-Id', newCorrelationId());
  return config;
});

interface ProblemDetail {
  title?: string;
  detail?: string;
  status?: number;
}

/** Pesan error yang ramah dari RFC 7807 / error jaringan. */
export function pesanError(err: unknown): string {
  if (err instanceof AxiosError) {
    const p = err.response?.data as ProblemDetail | undefined;
    if (p && typeof p === 'object' && (p.detail || p.title)) return p.detail || p.title || '';
    if (err.response) return `Permintaan gagal (HTTP ${err.response.status})`;
    return 'Layanan tidak dapat dihubungi';
  }
  return err instanceof Error ? err.message : String(err);
}

const get = <T>(url: string, params?: object) => http.get<T>(url, { params }).then((r) => r.data);
const post = <T>(url: string, body?: unknown) => http.post<T>(url, body).then((r) => r.data);

/** Unduh berkas (PDF) sebagai Blob – lewat axios agar header X-User/X-Correlation-Id ikut dan MSW bisa memock. */
const blob = (url: string, params?: object) =>
  http.get<Blob>(url, { params, responseType: 'blob' }).then((r) => r.data);

/** GET berpaging: array + total dari header X-Total-Count (originasi A6). */
const halaman = <T>(url: string, params?: object) =>
  http.get<T[]>(url, { params }).then((r) => ({
    data: Array.isArray(r.data) ? r.data : [],
    total: Number(r.headers['x-total-count'] ?? (Array.isArray(r.data) ? r.data.length : 0)),
  }));

const service = (prefix: string) => ({
  get: <T>(path: string, params?: object) => get<T>(`/${prefix}${path}`, params),
  post: <T>(path: string, body?: unknown) => post<T>(`/${prefix}${path}`, body),
  blob: (path: string, params?: object) => blob(`/${prefix}${path}`, params),
  halaman: <T>(path: string, params?: object) => halaman<T>(`/${prefix}${path}`, params),
});

export const originasi = service('originasi');
export const sertifikat = service('sertifikat');
export const klaim = service('klaim');
