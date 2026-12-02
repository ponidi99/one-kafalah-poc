# 06 – Panduan OpenShift: dari laptop sampai demo

POC dibangun di laptop dengan VS Code + Claude Code. Laptop **tidak memakai Docker/Podman**: JAR dan bundle frontend
dibangun di laptop, image dibangun di OpenShift, lalu aplikasi berjalan di OpenShift kantor.

```
Laptop (VS Code + Claude Code)                    OpenShift kantor
 ./mvnw package / npm run build                   project onekafalah-dev  (bersama, berubah tiap hari)
 bash scripts/ocp/build.sh <komponen> ── upload ─▶  BuildConfig ─▶ ImageStream ─▶ Deployment (rollout otomatis) ─▶ Route https
                                                   PostgreSQL 17 · Kafka 3.9 · Redpanda Console · WireMock IFG ID
 bash scripts/ocp/promote-demo.sh  (Senin) ──────▶ project onekafalah-demo (image dibekukan, khusus gladi & demo)
```

| Langkah | Siapa | Kapan | Waktu |
|---|---|---|---|
| 1. Siapkan laptop | semua | Rabu malam / Kamis pagi | 30 menit |
| 2. Repo + Claude Code | Andhika, lalu semua | Kamis pagi | 10 menit |
| 3. Login OpenShift | semua, tiap hari | – | 1 menit |
| 4. Preflight + bootstrap dev (prompt 0.1–0.2) | Andhika (cluster-admin) | Kamis pagi | 45 menit |
| 5. Kerangka layanan + deploy pertama (prompt 0.3–0.4) | developer per layanan | Kamis siang | 1–2 jam |
| 6. Loop harian (prompt A/B/C) | semua | Kamis–Minggu | – |
| 7. Debug dari IDE (opsional) | developer | bila perlu | – |
| 8. Demo environment + gladi (prompt D1–D2) | Andhika | Senin | 2 jam + gladi |

---
## 1. Siapkan laptop (sekali)

**Windows** (PowerShell sebagai Administrator):
```powershell
winget install Git.Git EclipseAdoptium.Temurin.21.JDK OpenJS.NodeJS.LTS jqlang.jq Microsoft.VisualStudioCode
git config --global core.autocrlf input
```
**macOS**: `brew install git openjdk@21 node jq openshift-cli` dan VS Code.

- **oc CLI**: OpenShift console → ikon **?** (kanan atas) → *Command Line Tools* → unduh `oc` sesuai OS, taruh di folder
  yang ada di PATH (Windows mis. `C:\tools\oc\oc.exe`). Versi `oc` sebaiknya sama dengan versi cluster.
- **VS Code**: pasang ekstensi **Claude Code** (anthropic.claude-code) lalu sign in. Atur terminal default ke
  **Git Bash** (Windows): `Ctrl+Shift+P` → *Terminal: Select Default Profile* → Git Bash. Semua script berbentuk bash.
- Maven tidak perlu dipasang (pakai `./mvnw`).

Cek (di Git Bash):
```bash
java -version   # 21.x (Temurin)
node -v         # LTS ≥ 22
oc version --client
jq --version && git --version
```

## 2. Repo dan Claude Code

```bash
# ekstrak one-kafalah-poc-kit.zip, lalu di folder one-kafalah-poc:
git init && git add . && git commit -m "chore: POC kit (OpenShift)"
# push ke Git internal kantor agar tim berbagi repo; branch per workstream: ws-a/originasi, ws-b/sertifikat-klaim, ws-c/frontend
```
- Buka **folder root repo** di VS Code, lalu buka panel Claude Code. `CLAUDE.md` (root + folder service) terbaca otomatis.
- `.claude/settings.json` sudah mengizinkan perintah aman tanpa bertanya (`./mvnw`, `npm`, `oc get/logs/describe`,
  `scripts/ocp/build.sh`, `curl`, `git commit`) dan memblokir `oc whoami -t` serta `oc delete project`.
  Perintah lain (mis. `oc delete pod`, `oc apply`) tetap minta persetujuan Anda.
- Prompt bertanda **[PLAN]**: pilih mode **Plan** di kotak prompt, baca rencananya, baru setujui.
- Mulai percakapan baru (`/clear`) setiap ganti tugas besar agar konteks tetap bersih.

## 3. Login OpenShift (tiap hari, token biasanya berlaku ±24 jam)

OpenShift console → nama user (kanan atas) → **Copy login command** → *Display Token* → salin perintah `oc login`,
lalu jalankan **di terminal VS Code**, bukan di chat Claude Code (agar token tidak masuk percakapan):
```bash
oc login --token=sha256~xxxx --server=https://api.<cluster>.<domain>:6443   # + --insecure-skip-tls-verify bila sertifikat self-signed
oc whoami && oc project onekafalah-dev
```
Claude Code memakai kubeconfig yang sama (`~/.kube/config`), jadi ikut login.

## 4. Preflight + bootstrap project dev (Andhika, cluster-admin)

1. Prompt **0.1 Preflight** (`docs/04-PROMPTS.md`). Hasil: `docs/ocp-preflight.md` + rekomendasi jalur.
2. Prompt **0.2 Bootstrap** → menjalankan `bash scripts/ocp/bootstrap.sh onekafalah-dev`, yang:
   - membuat project, ServiceAccount `onekafalah-infra` + SCC **anyuid** (khusus pod infra),
   - mengimpor image ke ImageStream lokal (postgres 17, kafka 3.9.0, redpanda-console, wiremock, eclipse-temurin 21-jre,
     nginx-unprivileged) sehingga build dan pod tidak bergantung pada internet saat demo,
   - membuat ConfigMap dari `infra/postgres` dan `infra/wiremock`, menerapkan `deploy/openshift/{infra,builds,apps}.yaml`,
   - otomatis memakai emptyDir bila cluster tidak punya StorageClass default.

**Checkpoint**: `oc get pods` → postgres, kafka, kafka-console, wiremock-ifgid `Running 1/1`; pod aplikasi
`ImagePullBackOff` (normal sebelum build). Route `kafka-console` terbuka di browser.

Kebutuhan resource per project: request ±0,8 vCPU / ±2,2 GiB, limit ±6 vCPU / ±5 GiB; build sesaat 1 GiB.

## 5. Kerangka layanan + deploy pertama

1. Prompt **0.3 [PLAN]** – tiap developer untuk layanannya (atau Andhika untuk ketiganya).
2. Prompt **0.4** – `bash scripts/ocp/build.sh services`, cek health/Swagger lewat Route, Flyway, memori pod.

**Checkpoint Kamis 17.00**: `source scripts/ocp/urls.sh && for u in $O $S $K; do curl -k -s $u/actuator/health; done`
→ tiga kali `{"status":"UP"...}`.

## 6. Loop harian (prompt A/B/C)

| Langkah | Perintah |
|---|---|
| Kerjakan satu prompt | Claude Code (Plan Mode untuk [PLAN]) |
| Unit test | `cd services/<svc> && ./mvnw test` |
| Deploy ke dev | `bash scripts/ocp/build.sh <svc>` (frontend: `... build.sh frontend`) – ±2–3 menit |
| Uji lewat Route | `source scripts/ocp/urls.sh && curl -k "$O/api/..."` atau Swagger `https://originasi-service-onekafalah-dev.<domain>/swagger-ui.html` |
| Log | `oc logs deploy/<svc> -f` · status `oc get pods` |
| Commit | `git commit` di branch workstream |

Aturan berbagi project dev:
- **Hanya pemilik layanan yang men-deploy layanannya** ke `onekafalah-dev` dari branch-nya. Frontend: Andhika.
- **Checkpoint 17.00**: merge ke `main`, Andhika menjalankan `bash scripts/ocp/build.sh all` dari `main`, lalu
  `bash scripts/reset-demo.sh && bash scripts/smoke-test.sh`. Dev env kembali sama dengan `main`.
- Frontend dev: `cd frontend && npm run dev` (http://localhost:5173), API diproksikan ke Route dev
  (`.env.development.local`, lihat `frontend/CLAUDE.md`).
- Rollback cepat: `oc rollout undo deploy/<svc>`.

## 7. Debug dari IDE (opsional)

Untuk breakpoint di satu layanan, tanpa Docker:
```bash
oc scale deploy/originasi-service --replicas=0        # hindari dua konsumen Kafka / dua publisher outbox
bash scripts/ocp/port-forward.sh                      # terminal terpisah: postgres 5432, kafka 29092, ifg-id 8091
bash scripts/ocp/registry-mode.sh local               # khusus originasi: URL Connection Registry → localhost
# jalankan dari IDE dengan env: DB_HOST=localhost KAFKA_BOOTSTRAP=localhost:29092 DB_USER=onekafalah DB_PASSWORD=onekafalah ODS_PASSWORD=onekafalah
# selesai:
bash scripts/ocp/registry-mode.sh cluster && oc scale deploy/originasi-service --replicas=1
```
Selama layanan di-scale 0, layanan lain di cluster yang memanggilnya akan gagal – beri tahu tim.

## 8. Demo environment, gladi, hari H

1. **Senin 12.00 code freeze** → prompt **D1**: `bash scripts/ocp/promote-demo.sh` membuat `onekafalah-demo`
   (infra sendiri, image disalin dari dev, tanpa BuildConfig), lalu reset + smoke test + reset.
2. Prompt **D2** (uji ketahanan) → `docs/demo-runbook.md`.
3. Gladi 2× penuh di `onekafalah-demo`; rekam video cadangan setiap segmen.
4. **Akses jaringan (risiko terbesar)**: pastikan laptop demo di lokasi IFG bisa membuka Route `*.apps.<domain>` kantor
   (VPN kantor, Route yang dipublikasikan IT, atau presentasi jarak jauh dari kantor). Uji Senin sore **dari luar
   jaringan kantor** (hotspot HP + VPN). Bila gagal: putar video cadangan.
5. Bookmark: portal, kafka-console, Swagger originasi, OpenShift console → *Topology* project `onekafalah-demo`
   (menunjukkan arsitektur hidup: 3 layanan domain, Kafka, PostgreSQL, panah koneksi).
6. Hari H, 60 menit sebelum: `oc get pods -n onekafalah-demo` (semua Ready), `OCP_NS=onekafalah-demo bash scripts/reset-demo.sh`.

Jangan scale layanan domain ke >1 replika saat demo (outbox publisher dan Flowable belum dirancang multi-replika);
bila ditanya soal skalabilitas, scale `frontend` saja dan jelaskan desain produksi (Bab 9).

## 9. Troubleshooting

| Gejala | Penyebab umum | Tindakan |
|---|---|---|
| bootstrap: `GAGAL <image>` | Cluster tidak bisa akses docker.io | Mirror dari laptop (lihat di bawah), lalu jalankan ulang bootstrap |
| Pod infra `CrashLoopBackOff`, log *permission denied* / *chown* | SCC anyuid tidak terpakai | `oc get pod <pod> -o jsonpath='{.metadata.annotations.openshift\.io/scc}'` harus `anyuid`; ulangi `oc adm policy add-scc-to-user anyuid -z onekafalah-infra`, hapus pod |
| PVC `Pending` | Tidak ada StorageClass default | Jalankan ulang bootstrap (otomatis emptyDir) atau isi `storageClassName` di `infra.yaml` |
| Kafka gagal start, error konfigurasi `port` | Env service link | Pastikan `enableServiceLinks: false` (sudah di manifest) |
| Build gagal menarik base image | ImageStream `eclipse-temurin` / `nginx-unprivileged` belum ada | `oc get is`; jalankan bootstrap / mirror |
| Pod aplikasi `CrashLoopBackOff` | Error startup (DB, Kafka, bean) | `oc logs deploy/<svc> --previous`; cek env `oc set env deploy/<svc> --list` |
| `OOMKilled` (di `oc describe pod`) | Limit 768 Mi kurang | Naikkan limit di `deploy/openshift/apps.yaml` ke 1Gi, `oc apply -f` |
| Route `503` / *Application is not available* | Pod belum Ready (start > 150 s) | `oc get pods`, `oc describe pod`; naikkan `startupProbe.failureThreshold` |
| Portal tampil, API `502` | Layanan belum Ready / salah path proxy | `oc get pods`; cek `frontend/nginx.conf` |
| Refresh halaman portal `404` | Router bukan BrowserRouter / fallback | `nginx.conf` sudah `try_files ... /index.html`; cek base path Vite `/` |
| PDF kosong / error font | Font tidak tersedia di pod | Pakai font extension DejaVu JasperReports (CLAUDE.md sertifikat-ijk) |
| `bash\r: No such file` (Windows) | Line ending CRLF | `.gitattributes` sudah memaksa LF; `git add --renormalize . ` lalu checkout ulang |
| `Unauthorized` / `oc` minta login | Token kedaluwarsa | Ulangi langkah 3 |

**Mirror image dari laptop** (cluster tanpa internet; laptop punya internet; tidak butuh Docker):
```bash
oc patch configs.imageregistry.operator.openshift.io/cluster --type merge -p '{"spec":{"defaultRoute":true}}'
REG=$(oc get route default-route -n openshift-image-registry -o jsonpath='{.spec.host}')
oc registry login --registry="$REG" --insecure=true
for m in library/postgres:17=postgres:17 apache/kafka:3.9.0=kafka:3.9.0 wiremock/wiremock:3.9.1=wiremock:3.9.1 \
         library/eclipse-temurin:21-jre=eclipse-temurin:21-jre nginxinc/nginx-unprivileged:1.28-alpine=nginx-unprivileged:1.28-alpine; do
  oc image mirror --insecure=true --filter-by-os=linux/amd64 "docker.io/${m%%=*}" "$REG/onekafalah-dev/${m##*=}"
done
oc image mirror --insecure=true --filter-by-os=linux/amd64 docker.redpanda.com/redpandadata/console:v2.8.0 "$REG/onekafalah-dev/redpanda-console:v2.8.0"
bash scripts/ocp/bootstrap.sh onekafalah-dev     # sekarang memakai image hasil mirror
```

## 10. Contekan

```bash
oc get pods                                   # status
oc logs deploy/klaim-service -f               # log
oc rollout restart deploy/originasi-service   # restart (±60 s)
oc rollout undo deploy/originasi-service      # kembali ke versi sebelumnya
oc get builds                                 # riwayat build; oc logs build/<nama>
oc adm top pods                               # pemakaian CPU/memori
source scripts/ocp/urls.sh [onekafalah-demo]  # URL Route → O S K F KC
OCP_NS=onekafalah-demo bash scripts/smoke-test.sh
```
