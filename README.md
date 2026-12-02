# One Kafalah – POC Kit (PT Platinumetrix Global Inovasi)

Kit untuk membangun POC demo IFG (Selasa, 8 Desember 2026) dengan Claude Code di VS Code dan menjalankannya di
**OpenShift kantor**. Arsitektur: 3 layanan domain (originasi, sertifikat-ijk, klaim) + React + PostgreSQL + Kafka.
Laptop tidak memakai Docker: JAR/bundle dibangun di laptop, image dibangun dan dijalankan di OpenShift.

## Isi kit
| Path | Isi |
|---|---|
| `CLAUDE.md` | Konteks proyek untuk Claude Code (stack, konvensi, runtime OpenShift, perintah) |
| `docs/01-POC-SPEC.md` | Spesifikasi: kriteria sukses, alur UC1/UC2, aturan bisnis, rumus IJK + test vector, konfigurasi |
| `docs/02-API-EVENTS.md` | Kontrak REST dan event Kafka (sumber kebenaran antar-workstream) |
| `docs/03-WORKSTREAMS-PLAN.md` | Pembagian tim, jadwal harian s.d. Senin, Definition of Done, fallback |
| `docs/04-PROMPTS.md` | Prompt Claude Code berurutan: WS-0 (OpenShift), WS-A/B/C, WS-D (demo), prompt bantuan |
| `docs/05-DEMO-SCRIPT.md` | Naskah demo 2 jam + data input + rencana cadangan (= uji penerimaan) |
| `docs/06-OPENSHIFT.md` | **Panduan langkah demi langkah**: laptop → login → bootstrap → build/deploy → demo → troubleshooting |
| `deploy/openshift/` | Manifest: `infra.yaml` (PostgreSQL, Kafka, Redpanda Console, WireMock), `apps.yaml`, `builds.yaml` |
| `scripts/ocp/` | `bootstrap.sh`, `build.sh`, `promote-demo.sh`, `urls.sh`, `port-forward.sh`, `registry-mode.sh` |
| `scripts/` | `smoke-test.sh` (uji end-to-end lewat Route), `reset-demo.sh`, SQL registry local/cluster |
| `services/*/` | `CLAUDE.md` per service, `Dockerfile`, migrasi Flyway (skema + data seed) |
| `frontend/` | `CLAUDE.md`, `Dockerfile`, `nginx.conf` |
| `infra/` | Init PostgreSQL (5 database + data ODS), mapping WireMock IFG ID A/B, `docker-compose.yml` (opsional) |
| `.claude/settings.json` | Izin perintah Claude Code (aman diizinkan / diblokir) |

## Prasyarat laptop
Git (Git Bash di Windows), JDK 21 (Temurin), Node LTS ≥ 22, `jq`, `oc` CLI, VS Code + ekstensi Claude Code,
akun OpenShift kantor. Detail: `docs/06-OPENSHIFT.md` §1.

## Mulai
```bash
git init && git add . && git commit -m "chore: POC kit (OpenShift)"
oc login --token=... --server=...           # dari OpenShift console > Copy login command
```
Lalu buka Claude Code dan ikuti `docs/04-PROMPTS.md` mulai WS-0 (0.1 preflight → 0.2 bootstrap → 0.3 kerangka →
0.4 deploy pertama).

## Project OpenShift
| Project | Isi | Diubah oleh |
|---|---|---|
| `onekafalah-dev` | infra + BuildConfig + build terbaru | `scripts/ocp/build.sh` (pemilik layanan) |
| `onekafalah-demo` | infra + image beku hasil promosi | hanya `scripts/ocp/promote-demo.sh` |

## Alamat (Route HTTPS, `source scripts/ocp/urls.sh [project]`)
| Komponen | Route |
|---|---|
| Portal (frontend) | `https://portal-<project>.<domain apps>` |
| originasi / sertifikat-ijk / klaim | `https://<service>-<project>.<domain apps>` (`/swagger-ui.html`) |
| Kafka Console (event jurnal) | `https://kafka-console-<project>.<domain apps>` |
| PostgreSQL, Kafka, IFG ID | hanya di dalam cluster; dari laptop lewat `scripts/ocp/port-forward.sh` |

## Ritme harian
Checkpoint 17.00: merge ke `main`, `bash scripts/ocp/build.sh all`, `bash scripts/reset-demo.sh && bash scripts/smoke-test.sh`,
update status di grup. Code freeze Senin 7 Des 12.00 → `promote-demo.sh`, gladi 2×, rekam video cadangan.

Semua data adalah data dummy fiktif. Jangan memakai data nasabah atau kredensial nyata.
