import { Navigate, Route, Routes } from 'react-router';
import type { ReactNode } from 'react';
import { RequireAuth, useAuth } from './auth/AuthContext';
import AppLayout from './layout/AppLayout';
import LoginPage from './pages/LoginPage';
import { DashboardPage, NotFoundPage } from './pages/pages';
import InboxKlaimPage from './pages/klaim/InboxKlaimPage';
import KlaimBaruPage from './pages/klaim/KlaimBaruPage';
import KlaimDetailPage from './pages/klaim/KlaimDetailPage';
import KlaimListPage from './pages/klaim/KlaimListPage';
import AuditPage from './pages/monitor/AuditPage';
import EventFahPage from './pages/monitor/EventFahPage';
import IntegrasiPage from './pages/monitor/IntegrasiPage';
import KoneksiPage from './pages/konfigurasi/KoneksiPage';
import MatriksPage from './pages/konfigurasi/MatriksPage';
import OdsPage from './pages/konfigurasi/OdsPage';
import PersetujuanKonfigurasiPage from './pages/konfigurasi/PersetujuanKonfigurasiPage';
import PksDetailPage from './pages/konfigurasi/PksDetailPage';
import PksListPage from './pages/konfigurasi/PksListPage';
import InboxPage from './pages/penjaminan/InboxPage';
import PermohonanBaruPage from './pages/penjaminan/PermohonanBaruPage';
import PermohonanDetailPage from './pages/penjaminan/PermohonanDetailPage';
import PermohonanListPage from './pages/penjaminan/PermohonanListPage';
import SertifikatDetailPage from './pages/sertifikat/SertifikatDetailPage';
import SertifikatListPage from './pages/sertifikat/SertifikatListPage';
import TagihanPage from './pages/sertifikat/TagihanPage';

/** Mitra hanya boleh membuka halaman permohonan; halaman lain diarahkan ke "Permohonan Baru". */
function Internal({ children }: { children: ReactNode }) {
  const { hasRole } = useAuth();
  return hasRole('MITRA') ? <Navigate to="/penjaminan/baru" replace /> : <>{children}</>;
}

export default function AppRoutes() {
  return (
    <Routes>
      <Route path="/login" element={<LoginPage />} />
      <Route element={<RequireAuth><AppLayout /></RequireAuth>}>
        <Route index element={<Internal><DashboardPage /></Internal>} />
        <Route path="penjaminan" element={<PermohonanListPage />} />
        <Route path="penjaminan/baru" element={<PermohonanBaruPage />} />
        <Route path="penjaminan/:id" element={<PermohonanDetailPage />} />
        <Route path="persetujuan" element={<Internal><InboxPage /></Internal>} />
        <Route path="tagihan-ijk" element={<Internal><TagihanPage /></Internal>} />
        <Route path="sertifikat" element={<Internal><SertifikatListPage /></Internal>} />
        <Route path="sertifikat/:id" element={<Internal><SertifikatDetailPage /></Internal>} />
        <Route path="klaim" element={<Internal><KlaimListPage /></Internal>} />
        <Route path="klaim/baru" element={<Internal><KlaimBaruPage /></Internal>} />
        <Route path="klaim/inbox" element={<Internal><InboxKlaimPage /></Internal>} />
        <Route path="klaim/:id" element={<Internal><KlaimDetailPage /></Internal>} />
        <Route path="konfigurasi">
          <Route index element={<Navigate to="pks" replace />} />
          <Route path="pks" element={<Internal><PksListPage /></Internal>} />
          <Route path="pks/:id" element={<Internal><PksDetailPage /></Internal>} />
          <Route path="persetujuan" element={<Internal><PersetujuanKonfigurasiPage /></Internal>} />
          <Route path="ods" element={<Internal><OdsPage /></Internal>} />
          <Route path="matriks" element={<Internal><MatriksPage /></Internal>} />
          <Route path="koneksi" element={<Internal><KoneksiPage /></Internal>} />
        </Route>
        <Route path="monitor">
          <Route index element={<Navigate to="audit" replace />} />
          <Route path="audit" element={<Internal><AuditPage /></Internal>} />
          <Route path="integrasi" element={<Internal><IntegrasiPage /></Internal>} />
          <Route path="event-fah" element={<Internal><EventFahPage /></Internal>} />
        </Route>
        <Route path="*" element={<NotFoundPage />} />
      </Route>
    </Routes>
  );
}
