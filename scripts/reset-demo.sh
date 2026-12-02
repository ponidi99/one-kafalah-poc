#!/usr/bin/env bash
# Mengembalikan data demo ke kondisi awal tanpa restart pod.
# Setiap service menyediakan POST /api/admin/reset-demo (hanya aktif di profil docker/demo) yang:
#  - menghapus data transaksi + process instance Flowable,
#  - mengembalikan konfigurasi ke versi seed (originasi), lalu menerbitkan config.changed agar cache service lain bersih.
set -euo pipefail
H=(-H "X-User: admin.konfig" -H "X-Roles: ADMIN_KONFIGURASI" -H "Content-Type: application/json")
# URL: bila O/S/K belum di-set, diambil dari Route project ${OCP_NS:-onekafalah-dev}.
#   OCP_NS=onekafalah-demo bash scripts/reset-demo.sh      # project demo
#   O=http://localhost:8081 S=... K=... bash scripts/reset-demo.sh   # service yang dijalankan dari IDE
if [ -z "${O:-}" ]; then source "$(dirname "$0")/ocp/urls.sh" "${OCP_NS:-onekafalah-dev}" >/dev/null; fi
for url in "$K" "$S" "$O"; do
  echo "reset $url"; curl ${CURL_OPTS:-} -fsS -X POST "${H[@]}" "$url/api/admin/reset-demo" >/dev/null
done
echo "OK – data demo kembali ke seed"
