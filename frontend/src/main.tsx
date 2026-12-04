import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import { BrowserRouter } from 'react-router';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { App as AntApp, ConfigProvider } from 'antd';
import idID from 'antd/locale/id_ID';
import { AuthProvider } from './auth/AuthContext';
import { mockedGroups } from './mocks/enabled';
import AppRoutes from './routes';
import { antdTheme } from './theme';
import './brand/brand.css';

const queryClient = new QueryClient({
  defaultOptions: { queries: { retry: 1, refetchOnWindowFocus: false, staleTime: 2000 } },
});

async function bootstrap() {
  // Build cluster memakai VITE_USE_MOCK=false: cabang ini (dan seluruh kode MSW) dibuang oleh bundler.
  if (import.meta.env.VITE_USE_MOCK !== 'false') {
    const groups = mockedGroups();
    if (groups.length) await (await import('./mocks/browser')).startMock(groups);
  }
  createRoot(document.getElementById('root')!).render(
    <StrictMode>
      <ConfigProvider locale={idID} theme={antdTheme}>
        <AntApp>
          <QueryClientProvider client={queryClient}>
            <AuthProvider>
              <BrowserRouter>
                <AppRoutes />
              </BrowserRouter>
            </AuthProvider>
          </QueryClientProvider>
        </AntApp>
      </ConfigProvider>
    </StrictMode>,
  );
}

void bootstrap();
