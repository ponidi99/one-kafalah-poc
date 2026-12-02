#!/usr/bin/env bash
# Menyiapkan project OpenShift untuk POC One Kafalah. Jalankan dari root repo (Git Bash / terminal) sebagai cluster-admin.
#   bash scripts/ocp/bootstrap.sh onekafalah-dev        # dev: infra + BuildConfig + aplikasi
#   bash scripts/ocp/bootstrap.sh onekafalah-demo demo  # demo: infra + aplikasi (image dipromosikan dari dev)
# Aman dijalankan ulang (idempoten).
set -euo pipefail
NS=${1:?Pakai: bootstrap.sh <project> [dev|demo]}
MODE=${2:-dev}
cd "$(dirname "$0")/../.."
D=deploy/openshift

oc whoami >/dev/null 2>&1 || { echo "Belum login. Jalankan 'oc login --token=... --server=...' dulu."; exit 1; }
echo "== Cluster: $(oc whoami --show-server)  user: $(oc whoami)  project: $NS  mode: $MODE"

# 1. Project
if ! oc get project "$NS" >/dev/null 2>&1; then
  oc new-project "$NS" --display-name="One Kafalah POC ($MODE)" --description="POC IFG One Kafalah – data dummy" >/dev/null
fi
oc project "$NS" >/dev/null

# 2. ServiceAccount infra + SCC anyuid (image PostgreSQL/Kafka/WireMock memakai UID bawaannya)
oc create sa onekafalah-infra --dry-run=client -o yaml | oc apply -f - >/dev/null
oc adm policy add-scc-to-user anyuid -z onekafalah-infra -n "$NS" >/dev/null
echo "== SCC anyuid diberikan ke SA onekafalah-infra"

# 3. Impor image ke ImageStream lokal (registry internal) + aktifkan lookup lokal.
#    Mode demo: bila image sudah ada di project dev, salin dari sana (digest sama, tanpa akses internet).
SRC_NS=${SRC_NS:-onekafalah-dev}
if [ "$MODE" = demo ] && oc get project "$SRC_NS" >/dev/null 2>&1; then
  oc policy add-role-to-group system:image-puller "system:serviceaccounts:$NS" -n "$SRC_NS" >/dev/null
fi
FAILED=()
import() {
  local is=$1 tag=$2 src=$3
  if [ "$MODE" = demo ] && oc get istag "$is:$tag" -n "$SRC_NS" >/dev/null 2>&1; then
    oc tag "$SRC_NS/$is:$tag" "$NS/$is:$tag" --reference-policy=local >/dev/null
    oc set image-lookup "$is" -n "$NS" >/dev/null
    echo "   ok   $is:$tag  <- $SRC_NS"
    return
  fi
  # Sumber image berubah (mis. pindah registry)? import-image --from menolak mengganti sumber tag yang sudah ada:
  # arahkan ulang dulu. Tag hasil mirror (push, tanpa spec.from) tidak disentuh.
  local cur; cur=$(oc get is "$is" -n "$NS" -o jsonpath="{.spec.tags[?(@.name==\"$tag\")].from.name}" 2>/dev/null || true)
  if [ -n "$cur" ] && [ "$cur" != "$src" ]; then
    oc tag --source=docker "$src" "$NS/$is:$tag" --reference-policy=local >/dev/null
  fi
  if oc import-image "$is:$tag" --from="$src" --confirm --reference-policy=local -n "$NS" >/dev/null 2>&1 \
     && oc get istag "$is:$tag" -n "$NS" >/dev/null 2>&1; then
    oc set image-lookup "$is" -n "$NS" >/dev/null
    echo "   ok   $is:$tag  <- $src"
  elif oc get istag "$is:$tag" -n "$NS" >/dev/null 2>&1; then
    oc set image-lookup "$is" -n "$NS" >/dev/null
    echo "   ok   $is:$tag  (impor gagal, memakai image yang sudah ada / hasil mirror)"
  else
    echo "   GAGAL $is:$tag <- $src"; FAILED+=("$is:$tag=$src")
  fi
}
echo "== Impor image"
import postgres         17          docker.io/library/postgres:17
import kafka            3.9.0       docker.io/apache/kafka:3.9.0
# Redpanda Console dari docker.io (image sama); proxy docker.redpanda.com kena rate limit pull anonim (toomanyrequests).
import redpanda-console v2.8.0      docker.io/redpandadata/console:v2.8.0
import wiremock         3.9.1       docker.io/wiremock/wiremock:3.9.1
if [ "$MODE" = dev ]; then
  import eclipse-temurin    21-jre      docker.io/library/eclipse-temurin:21-jre
  import nginx-unprivileged 1.28-alpine docker.io/nginxinc/nginx-unprivileged:1.28-alpine
fi

# 4. ConfigMap dari folder infra/ (sumber kebenaran tetap di repo)
oc create configmap postgres-init --from-file=infra/postgres/ --dry-run=client -o yaml | oc apply -f - >/dev/null
oc create configmap wiremock-ifgid-mappings --from-file=infra/wiremock/ifgid/mappings/ --dry-run=client -o yaml | oc apply -f - >/dev/null

# 5. Manifest
oc apply -f $D/infra.yaml >/dev/null
DEFAULT_SC=$(oc get sc -o jsonpath='{range .items[*]}{.metadata.annotations.storageclass\.kubernetes\.io/is-default-class}{"\n"}{end}' 2>/dev/null | grep -c true || true)
if [ "$DEFAULT_SC" = "0" ]; then
  echo "!! Tidak ada StorageClass default: PostgreSQL memakai emptyDir (data hilang bila pod restart; Flyway seed ulang)."
  oc set volume deploy/postgres --add --overwrite --name=data --type=emptyDir --mount-path=/var/lib/postgresql/data >/dev/null
  oc delete pvc postgres-data --ignore-not-found >/dev/null
fi
[ "$MODE" = dev ] && oc apply -f $D/builds.yaml >/dev/null
oc apply -f $D/apps.yaml >/dev/null
echo "== Manifest diterapkan"

# 6. Tunggu infra siap
for d in postgres kafka wiremock-ifgid kafka-console; do
  # Pod yang dibuat sebelum ImageStreamTag ada (impor gagal di run sebelumnya) tidak pernah me-resolve image lokal dan
  # macet di ImagePullBackOff selamanya: buat ulang pod-nya sekarang setelah impor/mirror berhasil.
  if oc get pods -n "$NS" -l app=$d -o jsonpath='{.items[*].status.containerStatuses[*].state.waiting.reason}' 2>/dev/null \
       | grep -qE 'ImagePullBackOff|ErrImagePull'; then
    echo "   $d macet ImagePullBackOff -> rollout restart"
    oc rollout restart deploy/$d -n "$NS" >/dev/null
  fi
  oc rollout status deploy/$d -n "$NS" --timeout=300s || { echo "!! $d belum siap: oc describe pod -l app=$d / oc logs deploy/$d"; }
done

# 7. Ringkasan
echo "== Database:"; oc exec deploy/postgres -n "$NS" -- psql -U onekafalah -d postgres -Atc \
  "select string_agg(datname, ', ' order by datname) from pg_database where datname not in ('template0','template1')" || true
echo "== Route:"; oc get route -n "$NS" -o custom-columns=NAME:.metadata.name,URL:.spec.host --no-headers | awk '{print "   " $1 "  https://" $2}'
if [ ${#FAILED[@]} -gt 0 ]; then
  echo "!! Impor image gagal (cluster mungkin tidak bisa akses internet). Mirror dari laptop – lihat docs/06-OPENSHIFT.md §Troubleshooting:"
  printf '   %s\n' "${FAILED[@]}"
  exit 2
fi
echo "== Selesai. Pod aplikasi ImagePullBackOff itu normal sampai build pertama (scripts/ocp/build.sh)."
