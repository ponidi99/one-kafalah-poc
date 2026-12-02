# Pakai dengan `source`:  source scripts/ocp/urls.sh [project]   (default onekafalah-dev)
# Mengekspor URL Route HTTPS untuk smoke-test.sh, reset-demo.sh, dan curl manual:
#   O=originasi  S=sertifikat-ijk  K=klaim  F=portal (frontend)  KC=Kafka Console
# CURL_OPTS=-k karena sertifikat Route bawaan cluster biasanya self-signed.
_ns=${1:-${OCP_NS:-onekafalah-dev}}
_r() { local h; h=$(oc get route "$1" -n "$_ns" -o jsonpath='{.spec.host}' 2>/dev/null); [ -n "$h" ] && echo "https://$h"; }
export O="$(_r originasi-service)" S="$(_r sertifikat-ijk-service)" K="$(_r klaim-service)" F="$(_r portal)" KC="$(_r kafka-console)"
export CURL_OPTS="-k"
echo "project $_ns"
echo "  O  = $O"; echo "  S  = $S"; echo "  K  = $K"; echo "  F  = $F"; echo "  KC = $KC"
unset -f _r; unset _ns
