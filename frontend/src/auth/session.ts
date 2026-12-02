// Sesi login dummy disimpan di localStorage; dibaca oleh interceptor axios dan AuthContext.
export interface Session {
  user: string;
  roles: string[];
}

const KEY = 'okp.auth';

export function readSession(): Session | null {
  try {
    const raw = localStorage.getItem(KEY);
    return raw ? (JSON.parse(raw) as Session) : null;
  } catch {
    return null;
  }
}

export function writeSession(s: Session | null) {
  if (s) localStorage.setItem(KEY, JSON.stringify(s));
  else localStorage.removeItem(KEY);
}
