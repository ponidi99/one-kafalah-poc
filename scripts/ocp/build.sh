#!/usr/bin/env bash
# Build di laptop (Maven / npm), lalu build image di OpenShift (BuildConfig binary) -> Deployment otomatis rollout.
#   bash scripts/ocp/build.sh originasi-service        # satu komponen
#   bash scripts/ocp/build.sh services                 # 3 layanan domain
#   bash scripts/ocp/build.sh all                      # 3 layanan + frontend
# Variabel: OCP_NS (default onekafalah-dev), RUN_TESTS=1 untuk menjalankan unit test sebelum package,
#   VITE_USE_MOCK (frontend, default false) – hanya untuk dev selama endpoint belum ter-deploy, mis.
#   VITE_USE_MOCK=originasi:tugas,sertifikat:tagihan,klaim bash scripts/ocp/build.sh frontend   (lihat frontend/CLAUDE.md)
set -euo pipefail
cd "$(dirname "$0")/../.."
NS=${OCP_NS:-onekafalah-dev}
TARGET=${1:?Pakai: build.sh <originasi-service|sertifikat-ijk-service|klaim-service|frontend|services|all>}
[ "$NS" = onekafalah-demo ] && { echo "Project demo hanya diisi lewat scripts/ocp/promote-demo.sh"; exit 1; }
oc whoami >/dev/null 2>&1 || { echo "Belum login ke OpenShift (oc login ...)"; exit 1; }

upload() {  # $1 komponen, $2 folder staging
  echo "== [$1] upload ke BuildConfig di $NS"
  oc start-build "$1" -n "$NS" --from-dir="$2" --follow --wait
  rm -rf "$2"
  sleep 5   # beri waktu trigger ImageStream memulai rollout baru
  oc rollout status "deploy/$1" -n "$NS" --timeout=300s
  echo "== [$1] OK"
}

build_service() {
  local s=$1 d="services/$1"
  [ -f "$d/mvnw" ] || { echo "$d belum berisi proyek Maven (jalankan prompt 0.3 dulu)"; exit 1; }
  echo "== [$s] maven package"
  if [ "${RUN_TESTS:-0}" = 1 ]; then (cd "$d" && ./mvnw -q -B package); else (cd "$d" && ./mvnw -q -B package -DskipTests); fi
  local jar; jar=$(ls "$d"/target/*.jar | grep -v -E -- '-(plain|sources|javadoc)\.jar$' | head -1)
  local stage; stage=$(mktemp -d)
  mkdir -p "$stage/target"
  cp "$d/Dockerfile" "$stage/"
  cp "$jar" "$stage/target/app.jar"
  upload "$s" "$stage"
}

build_frontend() {
  [ -f frontend/package.json ] || { echo "frontend belum dibuat (prompt C1)"; exit 1; }
  local mock=${VITE_USE_MOCK:-false}
  [ "$mock" = false ] || echo "== [frontend] PERHATIAN: build dengan mock MSW aktif: VITE_USE_MOCK=$mock"
  echo "== [frontend] npm build"
  (cd frontend && npm install --no-audit --no-fund && VITE_USE_MOCK="$mock" npm run build)
  local stage; stage=$(mktemp -d)
  cp frontend/Dockerfile frontend/nginx.conf "$stage/"
  cp -r frontend/dist "$stage/dist"
  upload frontend "$stage"
}

case "$TARGET" in
  originasi-service|sertifikat-ijk-service|klaim-service) build_service "$TARGET" ;;
  frontend) build_frontend ;;
  services) for s in originasi-service sertifikat-ijk-service klaim-service; do build_service "$s"; done ;;
  all) for s in originasi-service sertifikat-ijk-service klaim-service; do build_service "$s"; done; build_frontend ;;
  *) echo "Komponen tidak dikenal: $TARGET"; exit 1 ;;
esac
echo "== Route:"; oc get route -n "$NS" -o custom-columns=NAME:.metadata.name,URL:.spec.host --no-headers | awk '{print "   " $1 "  https://" $2}'
