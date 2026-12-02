#!/usr/bin/env bash
# Teruskan infra di onekafalah-dev ke laptop, untuk menjalankan SATU service dari IDE (debug cepat).
#   bash scripts/ocp/port-forward.sh        (Ctrl+C untuk berhenti)
# Laptop: postgres localhost:5432 · kafka localhost:29092 · IFG ID (WireMock) localhost:8091
# Lihat docs/06-OPENSHIFT.md §Debug dari IDE (scale 0 Deployment yang sama + scripts/ocp/registry-mode.sh local).
set -euo pipefail
NS=${OCP_NS:-onekafalah-dev}
pids=()
trap 'kill "${pids[@]}" 2>/dev/null' EXIT INT TERM
oc port-forward svc/postgres 5432:5432 -n "$NS" >/dev/null & pids+=($!)
oc port-forward svc/kafka 29092:29092 -n "$NS" >/dev/null & pids+=($!)
oc port-forward svc/wiremock-ifgid 8091:8080 -n "$NS" >/dev/null & pids+=($!)
echo "Port-forward aktif ($NS): postgres 5432, kafka 29092, ifg-id 8091. Ctrl+C untuk berhenti."
echo "Env untuk IDE: DB_HOST=localhost KAFKA_BOOTSTRAP=localhost:29092 DB_USER=onekafalah DB_PASSWORD=onekafalah ODS_PASSWORD=onekafalah"
wait
