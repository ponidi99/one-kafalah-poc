/// <reference types="vite/client" />

interface ImportMetaEnv {
  /** "true" (default dev) | "false" | daftar layanan dipisah koma: "originasi,sertifikat,klaim" */
  readonly VITE_USE_MOCK?: string;
  readonly VITE_PROXY_ORIGINASI?: string;
  readonly VITE_PROXY_SERTIFIKAT?: string;
  readonly VITE_PROXY_KLAIM?: string;
}
interface ImportMeta {
  readonly env: ImportMetaEnv;
}
