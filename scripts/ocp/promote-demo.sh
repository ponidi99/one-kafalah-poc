#!/usr/bin/env bash
# Code freeze: salin image terakhir dari onekafalah-dev ke onekafalah-demo, rollout, reset data, lalu smoke test.
#   bash scripts/ocp/promote-demo.sh
# Project demo tidak punya BuildConfig: isinya hanya berubah lewat script ini, sehingga stabil untuk gladi dan demo.
set -euo pipefail
cd "$(dirname "$0")/../.."
SRC=${SRC_NS:-onekafalah-dev}
DST=${DST_NS:-onekafalah-demo}
TAG=demo-$(date +%Y%m%d-%H%M)
APPS="originasi-service sertifikat-ijk-service klaim-service frontend"

oc whoami >/dev/null 2>&1 || { echo "Belum login ke OpenShift (oc login ...)"; exit 1; }
oc get project "$DST" >/dev/null 2>&1 || bash scripts/ocp/bootstrap.sh "$DST" demo
oc policy add-role-to-group system:image-puller "system:serviceaccounts:$DST" -n "$SRC" >/dev/null

echo "== Promosi image $SRC -> $DST (snapshot $TAG)"
for c in $APPS; do
  oc tag "$SRC/$c:latest" "$SRC/$c:$TAG" >/dev/null                          # jejak versi di dev
  oc tag "$SRC/$c:$TAG" "$DST/$c:latest" --reference-policy=local >/dev/null # memicu rollout di demo
  echo "   $c  $(oc get istag "$c:$TAG" -n "$SRC" -o jsonpath='{.image.metadata.name}')"
done
sleep 5
for c in $APPS; do oc rollout status "deploy/$c" -n "$DST" --timeout=300s; done

export OCP_NS=$DST
source scripts/ocp/urls.sh "$DST" >/dev/null
bash scripts/reset-demo.sh
bash scripts/smoke-test.sh
bash scripts/reset-demo.sh
echo "== Demo siap: $F  (Kafka Console: $KC)"
echo "   Rollback: oc tag $SRC/<komponen>:<tag-sebelumnya> $DST/<komponen>:latest"
