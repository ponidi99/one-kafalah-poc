import { defineConfig, loadEnv, type ProxyOptions } from 'vite';
import react from '@vitejs/plugin-react';

// Path API sama di dev dan di cluster (nginx.conf): /api/<layanan>/* -> <layanan>/api/*
// Target dev dari .env.development.local (Route onekafalah-dev, lihat frontend/CLAUDE.md).
export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), '');
  const proxy = (name: string, target: string): [string, ProxyOptions] => [
    `/api/${name}`,
    {
      target,
      changeOrigin: true,
      secure: false, // sertifikat Route bawaan cluster self-signed
      rewrite: (p) => p.replace(new RegExp(`^/api/${name}`), '/api'),
    },
  ];
  return {
    base: '/',
    plugins: [react()],
    server: {
      port: 5173,
      proxy: Object.fromEntries([
        proxy('originasi', env.VITE_PROXY_ORIGINASI || 'http://localhost:8081'),
        proxy('sertifikat', env.VITE_PROXY_SERTIFIKAT || 'http://localhost:8082'),
        proxy('klaim', env.VITE_PROXY_KLAIM || 'http://localhost:8083'),
      ]),
    },
  };
});
