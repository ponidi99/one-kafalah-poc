# Preflight OpenShift – POC One Kafalah

Dijalankan: **Rabu 2 Des 2026**, oleh `kube:admin`, dari laptop Andhika (macOS arm64). Hanya perintah baca (`oc get`,
`oc auth can-i`, `oc adm top`, `oc describe node`); tidak ada yang diubah di cluster.

**Rekomendasi jalur bootstrap: NORMAL** (`bash scripts/ocp/bootstrap.sh onekafalah-dev`), dengan cadangan mirror
(docs/06 §9) bila impor image dari docker.io gagal. Ada StorageClass default (Ceph RBD), registry internal aktif, tidak
ada kuota/LimitRange, dan kapasitas worker sangat longgar.

> **Perhatian:** cluster ini adalah **IBM TechZone** (`itz-myf2cg`, `*.wdc07.techzone.ibm.com`, node berumur ±2 jam),
> bukan OpenShift kantor PGI seperti yang diasumsikan di CLAUDE.md dan docs/06. Lihat bagian *Risiko* di bawah.

## Cluster

| Cek | Hasil | Dampak | Tindakan |
|---|---|---|---|
| Server API | `https://api.itz-myf2cg.infra01-lb.wdc07.techzone.ibm.com:6443` | Cluster TechZone (reservasi sementara) | Pastikan tanggal berakhir reservasi **setelah Selasa 8 Des 2026** (lihat Risiko) |
| Versi cluster | OpenShift **4.20.29** (Kubernetes v1.33.13), channel `stable-4.20`, update `Completed` | Sesuai: `oc import-image`, `oc set image-lookup`, BuildConfig binary didukung | – |
| Versi `oc` (laptop) | Client **5.0.1** | Beda major dengan server 4.20. Perintah dasar jalan (preflight ini OK), tapi ada risiko perbedaan perilaku `oc adm`/`oc image mirror` | Disarankan unduh `oc` 4.20 dari console (*?* → *Command Line Tools*); bila tetap 5.0.1, cek ulang bila ada error aneh |
| User | `kube:admin` | Akun bootstrap bawaan, token dipakai bersama | Untuk tim: buat user per developer (htpasswd/IdP) dengan role `admin` di `onekafalah-dev`; jangan bagikan token kube:admin |
| Cluster-admin | `oc auth can-i '*' '*' --all-namespaces` → **yes** | Bootstrap bisa memberi SCC `anyuid` dan membuat project | – |
| Apps domain | `apps.itz-myf2cg.infra01-lb.wdc07.techzone.ibm.com` | Route akan berbentuk `https://<nama>-onekafalah-dev.apps.itz-myf2cg…` | Uji akses Route dari jaringan IFG / hotspot (docs/06 §8.4) |
| Node | 3 master (NoSchedule) + **5 worker** Ready, RHCOS 9.6, amd64 | Pod hanya di worker | – |

## Storage dan registry

| Cek | Hasil | Dampak | Tindakan |
|---|---|---|---|
| StorageClass default | **`ocs-storagecluster-ceph-rbd` (default)**, binding `Immediate`, expansion on. Ada juga CephFS & NooBaa | PVC `postgres-data` (2 Gi, RWO) langsung Bound; data PostgreSQL bertahan saat pod restart | Jalur normal; tidak perlu emptyDir |
| Image registry internal | `managementState: Managed`, operator `Available=True, Degraded=False` | BuildConfig dan ImageStream lokal bisa dipakai | – |
| Storage registry | PVC `registry-storage-pvc` 100 Gi (CephFS, RWX), Bound | Ruang cukup untuk ±10 image (base + 4 aplikasi × beberapa versi) | – |
| Route registry | `defaultRoute: true` → `default-route-openshift-image-registry.apps.itz-myf2cg…` | Jalur mirror dari laptop (docs/06 §9) siap tanpa `oc patch` tambahan | – |

## Akses internet dari cluster

| Cek | Hasil | Dampak | Tindakan |
|---|---|---|---|
| Proxy cluster | Tidak ada (`proxy/cluster` kosong) | Egress langsung | – |
| Mirror (ICSP/IDMS/ITMS) | Tidak ada | Cluster bukan disconnected | – |
| ImageStream bawaan `openshift` | 59 ImageStream, **0 error impor** (registry.redhat.io) | Cluster punya akses internet keluar | – |
| docker.io dari cluster | Diuji saat bootstrap: **semua image docker.io OK** | – | – |
| docker.redpanda.com | **`toomanyrequests`** (rate limit pull anonim), dari cluster **dan** dari laptop | Mirror dari laptop juga tidak menolong | Sudah diperbaiki: Redpanda Console diambil dari `docker.io/redpandadata/console` (lihat *Hasil bootstrap*) |

## Kuota project

| Cek | Hasil | Dampak | Tindakan |
|---|---|---|---|
| Project request template | Tidak ada (`project.config/cluster` spec kosong, tidak ada template di `openshift-config`) | Project baru tanpa ResourceQuota/LimitRange bawaan | – |
| ClusterResourceQuota | Tidak ada | – | – |
| ResourceQuota/LimitRange di namespace non-sistem | Tidak ada | Semua pod memakai request/limit dari manifest | Tetap patuhi anggaran di CLAUDE.md (cluster boleh longgar, demo harus disiplin) |
| `onekafalah-dev` | **Sudah ada** (dibuat 2 Des 16:14 UTC oleh kube:admin), masih kosong (hanya SA bawaan) | `bootstrap.sh` idempoten: melewati `new-project` dan melanjutkan | Tidak perlu dihapus |
| `onekafalah-demo` | Belum ada | Dibuat oleh `promote-demo.sh` hari Senin | – |
| Pod Security | Label `MinimallySufficientPodSecurityStandard: baseline` | Pod infra dengan SCC `anyuid` lolos | – |

## Kapasitas vs kebutuhan POC

Kebutuhan dihitung dari `deploy/openshift/{infra,apps,builds}.yaml`:

| Per project | Request | Limit |
|---|---|---|
| Infra (postgres, kafka, kafka-console, wiremock) | 400m / 960 Mi | 3 vCPU / 2.3 Gi |
| Aplikasi (3 layanan + frontend) | 320m / 1.16 Gi | 3.5 vCPU / 2.4 Gi |
| **Total per project** | **0.72 vCPU / 2.1 GiB** (±0.8 / ±2.2) | **6.5 vCPU / 4.7 GiB** (±6.5 / ±5) |
| **2 project + 1 build sesaat** | **±2.4 vCPU / ±5.2 GiB** (build hanya punya limit → request = limit 1 vCPU / 1 Gi) | **±14 vCPU / ±10.4 GiB** |

Kapasitas worker (`oc describe node`, `oc adm top nodes`):

| Worker | Allocatable | Sudah di-request | Sisa untuk request | Pemakaian aktual |
|---|---|---|---|---|
| worker-1 | 31.5 vCPU / 124.6 GiB | 2.8 vCPU / 11.8 GiB | 28.7 vCPU / 112.8 GiB | 0.6 vCPU / 5.8 GiB |
| worker-2 | 31.5 / 124.6 | 2.3 / 10.3 | 29.2 / 114.3 | 0.4 / 2.8 |
| worker-3 | 31.5 / 124.6 | 3.1 / 9.5 | 28.4 / 115.1 | 0.9 / 5.9 |
| worker-4 | 31.5 / 124.6 | 2.2 / 6.4 | 29.3 / 118.2 | 0.4 / 2.7 |
| worker-5 | 31.5 / 124.6 | 3.3 / 11.3 | 28.2 / 113.3 | 0.5 / 3.3 |
| **Total** | **157.5 vCPU / 623 GiB** | **13.7 vCPU / 49.4 GiB** | **±144 vCPU / ±574 GiB** | **±2.7 vCPU / ±20 GiB** |

**Kesimpulan:** kebutuhan POC (dua project + build) kurang dari **2 % CPU dan 1 % memori** sisa request cluster.
Bahkan seluruh **limit** (±14 vCPU / ±10.4 GiB) muat di satu worker. Kapasitas bukan risiko. Pod tunggal terbesar
(Kafka 1 GiB, build 1 GiB) jauh di bawah sisa per node.

## Laptop

| Cek | Hasil | Dampak | Tindakan |
|---|---|---|---|
| `java -version` | Temurin **21.0.13.1** LTS (arm64), `JAVA_HOME` ke temurin-21 | Sesuai (harus 21) | – |
| `node -v` | **v24.23.0** | Sesuai (≥ 20; docs/06 menyebut ≥ 22) | – |
| `npm -v` | 11.21.3 | OK | – |
| `jq --version` | jq-1.8.2 | OK | – |
| `git --version` | 2.56.1 | OK | – |
| Arsitektur laptop | Apple Silicon (arm64) | Tidak masalah: JAR/dist portabel, image dibangun di cluster (amd64). Mirror sudah memakai `--filter-by-os=linux/amd64` | – |
| Developer lain | Belum dicek | – | Tiap developer menjalankan cek di docs/06 §1 |

## Risiko dan tindakan sebelum bootstrap

1. **Reservasi TechZone bisa berakhir sebelum demo.** Cek tanggal berakhirnya reservasi di portal TechZone. Bila sebelum
   **8 Des 2026**, perpanjang sekarang. Bila tidak bisa diperpanjang, siapkan rencana pindah ke cluster lain
   (repo + `bootstrap.sh` + `build.sh all` ±1 jam).
2. **Cluster ini bukan cluster kantor PGI.** Konfirmasi dengan tim bahwa demo memang di TechZone. Ini mengubah analisis
   akses jaringan di docs/06 §8.4: Route `*.apps.itz-myf2cg…techzone.ibm.com` kemungkinan bisa diakses dari internet,
   tapi tetap harus diuji dari jaringan IFG. Pertimbangkan apakah IFG boleh melihat domain IBM di URL.
3. **Rate limit Docker Hub** pada IP egress bersama: bila impor gagal, pakai jalur mirror (docs/06 §9).
   `bootstrap.sh` menyalin image ke registry internal, jadi setelah berhasil sekali tidak ada pull ke docker.io lagi.
4. **`oc` 5.0.1 vs server 4.20**: samakan versi bila memungkinkan.
5. **`kube:admin`**: buat akun per developer sebelum Kamis supaya token admin tidak beredar.

## Hasil bootstrap `onekafalah-dev` (prompt 0.2, 2 Des 2026)

Jalur: **normal** (PVC, impor langsung dari internet). Butuh 4 kali menjalankan `bootstrap.sh`: tiga masalah
di bawah ini ditemukan dan diperbaiki di repo, bukan dengan patch manual di cluster.

| Verifikasi | Hasil |
|---|---|
| Pod infra | postgres, kafka, kafka-console, wiremock-ifgid **Running 1/1**; pod aplikasi `ImagePullBackOff` (normal sebelum build) |
| PostgreSQL | PVC `postgres-data` **Bound** 2 Gi di `ocs-storagecluster-ceph-rbd`; pod memakai SCC `anyuid` |
| (1) Database | `originasi`, `sertifikat_ijk`, `klaim`, `ods_jpas`, `ods_jamsyar` ada; `nasabah_existing` berisi **3 baris** di `ods_jpas` dan **3 baris** di `ods_jamsyar` |
| (2) Kafka | `kafka-topics.sh` create → list → delete topic `preflight-test` berhasil |
| (3) WireMock | via `oc port-forward svc/wiremock-ifgid 8091:8080`: `/a/health` → 200 `{"status":"UP","instance":"IFG-ID-A"}`, `/b/health` → 200 `IFG-ID-B` |
| (4) Route kafka-console | `curl -k https://kafka-console-onekafalah-dev.apps.itz-myf2cg…` → **HTTP 200** |

### Perbaikan

| # | Gejala | Penyebab | Perbaikan (file) |
|---|---|---|---|
| 1 | `GAGAL redpanda-console:v2.8.0`; status ImageStream `toomanyrequests: You have reached your unauthenticated pull rate limit` | `docker.redpanda.com` adalah proxy ke Docker Hub dengan kuota anonim sendiri yang sudah habis (juga dari laptop, jadi mirror tidak menolong) | Sumber image diganti ke `docker.io/redpandadata/console:v2.8.0` (image sama, repo resmi Redpanda di Docker Hub) – `scripts/ocp/bootstrap.sh`, perintah mirror di `docs/06-OPENSHIFT.md` §9 |
| 2 | Run ulang tetap `GAGAL`: `the tag "v2.8.0" points to "docker.redpanda.com/…" - use the 'tag' command` | `oc import-image --from` tidak mau mengganti sumber tag yang sudah ada, jadi bootstrap tidak idempoten saat sumber image berubah | `import()` di `bootstrap.sh`: bila `spec.from` tag berbeda dari sumber baru, arahkan ulang dulu dengan `oc tag --source=docker`. Tag hasil mirror (tanpa `spec.from`) tidak disentuh |
| 3 | Setelah image ada, kafka-console tetap `ImagePullBackOff` (menarik `docker.io/library/redpanda-console`) | Pod dibuat saat ImageStreamTag belum ada, jadi nama image tidak di-resolve ke registry internal (resolusi hanya saat pod dibuat). `rollout restart` tidak menolong karena strategi `RollingUpdate`: pod lama yang tidak pernah Ready menahan pod baru, sehingga ReplicaSet menumpuk | `deploy/openshift/infra.yaml`: kafka-console dan wiremock-ifgid memakai `strategy: Recreate` (seperti postgres/kafka; `rollingUpdate: null` agar `oc apply` bisa mengubah Deployment yang sudah ada). `bootstrap.sh` langkah 6: deployment infra yang podnya `ImagePullBackOff`/`ErrImagePull` di-`rollout restart` sebelum ditunggu |

Catatan: `bootstrap.sh` tetap keluar dengan kode 0 walau ada deployment infra yang belum siap (hanya mencetak `!!`).
Selalu periksa output dan `oc get pods` setelah bootstrap.

## Langkah berikut

Prompt **0.3 [PLAN]** – kerangka layanan, lalu **0.4** `bash scripts/ocp/build.sh services`.
