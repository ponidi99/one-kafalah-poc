# frontend (Vite dev 5173) – WS-C

React 19 + Vite + TypeScript + Ant Design 6 (+ @ant-design/icons 6; no v5 React-19 patch needed) + TanStack Query +
React Router. UI in Bahasa Indonesia.
Screens and flow: `docs/05-DEMO-SCRIPT.md` (that is the acceptance test). API: `docs/02-API-EVENTS.md`.

- API paths (same in dev and in the cluster): `/api/originasi/*` → originasi `/api/*`, `/api/sertifikat/*` →
  sertifikat-ijk `/api/*`, `/api/klaim/*` → klaim `/api/*`. Always call these relative paths; never absolute URLs.
- Dev (`npm run dev`): Vite proxy targets come from `.env.development.local` (not committed):
  `VITE_PROXY_ORIGINASI`, `VITE_PROXY_SERTIFIKAT`, `VITE_PROXY_KLAIM` = the Route URLs of `onekafalah-dev`
  (`source scripts/ocp/urls.sh` prints them), default `http://localhost:8081/8082/8083`. Proxy options:
  `changeOrigin: true`, `secure: false` (self-signed Route cert), rewrite `^/api/<name>` → `/api`. Read them with
  `loadEnv` in `vite.config.ts`.
- Cluster: `frontend/Dockerfile` + `frontend/nginx.conf` (nginx-unprivileged, port 8080) serve `dist/` and proxy the same
  paths to the Services. Do not change these files. Deploy: `bash scripts/ocp/build.sh frontend` (runs `npm run build`
  with `VITE_USE_MOCK=${VITE_USE_MOCK:-false}`). Use `BrowserRouter` – nginx falls back to `index.html`.
- Login page = pick a dummy user (docs/01 §3); store user + roles; axios interceptor adds `X-User`, `X-Roles`,
  `X-Correlation-Id`.
- Menu by role: Mitra sees only "Permohonan Baru" and "Daftar Permohonan".
- Money format `Rp 1.234.567` (id-ID, no decimals); dates `dd MMM yyyy`.
- Status colours: DISETUJUI green, MENUNGGU_PERSETUJUAN blue, DITOLAK/DITOLAK_SISTEM red, LUNAS green, BELUM_BAYAR orange.
- Config screens must show the diff (sebelum vs sesudah) in the approval view, and the test-connection result with latency.
- Use MSW mocks (`src/mocks`) built from docs/02 and the deployed DTOs until the backend endpoint exists.
  `VITE_USE_MOCK` = `true` | `false` | comma list of whole services (`klaim`) or endpoint groups (`originasi:tugas`);
  groups are in `src/mocks/enabled.ts` (originasi: konfigurasi, koneksi, permohonan, tugas, monitor; sertifikat: ijk,
  tagihan, outbox; klaim). Drop a group from the list as soon as its endpoint is deployed to `onekafalah-dev`.
  Dev cluster with partial mocks: `VITE_USE_MOCK=<list> bash scripts/ocp/build.sh frontend`; the header then shows an
  orange "MOCK: …" tag. Mocked groups keep their own in-memory data (e.g. mock permohonan reads mock PKS params, lost on
  reload). Before code freeze / `promote-demo.sh` the frontend must be built with `VITE_USE_MOCK=false` (no tag).
- Keep the demo path fast: preview IJK debounce 400 ms, refetch inbox every 5 s.
