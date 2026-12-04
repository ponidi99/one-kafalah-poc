/// <reference types="vite/client" />

interface ImportMetaEnv {
  /** "true" (default dev) | "false" | daftar layanan dipisah koma: "originasi,sertifikat,klaim" */
  readonly VITE_USE_MOCK?: string;
  readonly VITE_PROXY_ORIGINASI?: string;
  readonly VITE_PROXY_SERTIFIKAT?: string;
  readonly VITE_PROXY_KLAIM?: string;
  /** Hanya npm run dev: URL Route kafka-console (source scripts/ocp/urls.sh → KC). */
  readonly VITE_KAFKA_CONSOLE_URL?: string;
}
interface ImportMeta {
  readonly env: ImportMetaEnv;
}
