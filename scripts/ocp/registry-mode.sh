#!/usr/bin/env bash
# Ubah URL Connection Registry di DB originasi (onekafalah-dev) tanpa perlu psql di laptop.
#   bash scripts/ocp/registry-mode.sh local     # originasi-service dijalankan dari IDE (pakai port-forward)
#   bash scripts/ocp/registry-mode.sh cluster   # kembali ke hostname Service OpenShift (nilai seed)
# Jangan dipakai di onekafalah-demo.
set -euo pipefail
cd "$(dirname "$0")/../.."
NS=${OCP_NS:-onekafalah-dev}
[ "$NS" = onekafalah-demo ] && { echo "Tidak boleh di project demo"; exit 1; }
case "${1:-}" in
  local)   SQL=scripts/registry-local.sql ;;
  cluster) SQL=scripts/registry-cluster.sql ;;
  *) echo "Pakai: registry-mode.sh local|cluster"; exit 1 ;;
esac
oc exec -i deploy/postgres -n "$NS" -- psql -U onekafalah -d originasi -v ON_ERROR_STOP=1 < "$SQL"
oc exec deploy/postgres -n "$NS" -- psql -U onekafalah -d originasi -Atc "select kode || ' = ' || url from connection_registry order by kode"
echo "Catatan: restart/evict cache originasi-service agar URL baru terbaca (atau approve ulang lewat UI)."
