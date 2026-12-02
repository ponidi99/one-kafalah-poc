import { createContext, useCallback, useContext, useMemo, useState, type ReactNode } from 'react';
import { Navigate, useLocation } from 'react-router';
import { useQueryClient } from '@tanstack/react-query';
import { readSession, writeSession, type Session } from './session';
import { simpanTerakhir } from './users';

interface AuthValue {
  session: Session | null;
  hasRole: (...roles: string[]) => boolean;
  login: (s: Session) => void;
  logout: () => void;
}

const AuthContext = createContext<AuthValue | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
  const [session, setSession] = useState<Session | null>(readSession);
  const qc = useQueryClient();

  const login = useCallback(
    (s: Session) => {
      writeSession(s);
      simpanTerakhir(s.user);
      qc.clear(); // data cache milik user sebelumnya (mis. inbox) tidak boleh terbawa
      setSession(s);
    },
    [qc],
  );
  const logout = useCallback(() => {
    writeSession(null);
    qc.clear();
    setSession(null);
  }, [qc]);
  const hasRole = useCallback(
    (...roles: string[]) => !!session && roles.some((r) => session.roles.includes(r)),
    [session],
  );

  const value = useMemo(() => ({ session, hasRole, login, logout }), [session, hasRole, login, logout]);
  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthValue {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('useAuth harus dipakai di dalam AuthProvider');
  return ctx;
}

export function RequireAuth({ children }: { children: ReactNode }) {
  const { session } = useAuth();
  const location = useLocation();
  if (!session) return <Navigate to="/login" replace state={{ from: location.pathname }} />;
  return <>{children}</>;
}
