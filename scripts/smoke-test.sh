#!/usr/bin/env bash
# Uji end-to-end alur demo lewat API (butuh curl + jq). Keluar dengan kode ≠ 0 bila ada langkah gagal.
set -euo pipefail
# URL: bila O/S/K belum di-set, diambil dari Route project ${OCP_NS:-onekafalah-dev}.
#   OCP_NS=onekafalah-demo bash scripts/smoke-test.sh      # project demo
#   O=http://localhost:8081 S=... K=... bash scripts/smoke-test.sh   # service yang dijalankan dari IDE
if [ -z "${O:-}" ]; then source "$(dirname "$0")/ocp/urls.sh" "${OCP_NS:-onekafalah-dev}" >/dev/null; fi
hdr() { H=(-H "X-User: $1" -H "X-Roles: $2" -H "Content-Type: application/json" -H "X-Correlation-Id: smoke-$RANDOM"); }
post() { local u=$1 r=$2 url=$3 body=${4:-'{}'}; hdr "$u" "$r"; curl ${CURL_OPTS:-} -fsS "${H[@]}" -X POST "$url" -d "$body"; }
get()  { local u=$1 r=$2 url=$3; hdr "$u" "$r"; curl ${CURL_OPTS:-} -fsS "${H[@]}" "$url"; }
ok()   { echo "✔ $*"; }
fail() { echo "✘ $*"; exit 1; }

# 0. kesehatan
for u in $O $S $K; do curl ${CURL_OPTS:-} -fsS "$u/actuator/health" | jq -e '.status=="UP"' >/dev/null || fail "health $u"; done; ok "semua service UP"

# 1. UC1 – CAC
P=$(post maker.jkt MAKER_CABANG $O/api/permohonan '{"pksId":1,"nik":"3273011505850001","namaTerjamin":"Ahmad Fauzi","plafond":300000000,"tenorBulan":24,"marginPerTahun":0.10,"tanggalAkad":"2026-12-08","asalData":"BARU","kodeCabang":"JKT"}')
echo "$P" | jq -e '.jenis=="CAC" and .status=="DISETUJUI" and (.ijk|tostring|test("^483652[01]"))' >/dev/null || fail "UC1 CAC: $P"
ok "UC1 CAC disetujui, IJK $(echo "$P" | jq .ijk), CIF $(echo "$P" | jq -r .cif)"
sleep 3
T=$(get maker.jkt MAKER_CABANG "$S/api/tagihan-ijk?status=BELUM_BAYAR" | jq -r --arg n "$(echo "$P" | jq -r .nomor)" '[.[]|select(.nomorPermohonan==$n)][0].id')
[ "$T" != "null" ] || fail "tagihan IJK tidak terbentuk"
SER=$(post maker.jkt MAKER_CABANG "$S/api/tagihan-ijk/$T/bayar")
NOMOR=$(echo "$SER" | jq -r .nomorSertifikat); [ "$NOMOR" != "null" ] || fail "sertifikat tidak terbit: $SER"
NOMOR_Q=$(jq -rn --arg v "$NOMOR" '$v|@uri')   # nomor berisi '/': selalu lewat ?nomor=, bukan path
get maker.jkt MAKER_CABANG "$S/api/sertifikat/detail?nomor=$NOMOR_Q" | jq -e --arg n "$NOMOR" '.nomor==$n and .statusIjk=="LUNAS" and (.klaimParams|type=="object")' >/dev/null || fail "detail sertifikat $NOMOR"
PDF_OUT=$(mktemp "${TMPDIR:-/tmp}/sertifikat.XXXXXX")
curl ${CURL_OPTS:-} -fsS -o "$PDF_OUT" "$S/api/sertifikat/pdf?nomor=$NOMOR_Q" && head -c 4 "$PDF_OUT" | grep -q "%PDF" || fail "PDF sertifikat"
rm -f "$PDF_OUT"
ok "sertifikat $NOMOR terbit + PDF"

# 2. UC1 – CBC dengan 3 level
P2=$(post maker.jkt MAKER_CABANG $O/api/permohonan '{"pksId":1,"nik":"3273012003900002","namaTerjamin":"Siti Rahmawati","plafond":1200000000,"tenorBulan":36,"marginPerTahun":0.10,"tanggalAkad":"2026-12-08","asalData":"BARU","kodeCabang":"JKT"}')
echo "$P2" | jq -e '.jenis=="CBC" and .status=="MENUNGGU_PERSETUJUAN"' >/dev/null || fail "UC1 CBC: $P2"
for pair in "checker.jkt CHECKER_CABANG" "kacab.jkt KEPALA_CABANG" "kawil.jabar KEPALA_WILAYAH"; do
  set -- $pair; sleep 1
  TID=$(get "$1" "$2" "$O/api/tugas?role=$2" | jq -r --argjson id "$(echo "$P2" | jq .id)" '[.[]|select(.permohonanId==$id)][0].taskId')
  [ "$TID" != "null" ] || fail "tugas $2 tidak ada"
  post "$1" "$2" "$O/api/tugas/$TID/selesai" '{"keputusan":"SETUJU","catatan":"smoke"}' >/dev/null
done
get maker.jkt MAKER_CABANG "$O/api/permohonan/$(echo "$P2" | jq .id)" | jq -e '.status=="DISETUJUI"' >/dev/null || fail "CBC belum disetujui"
ok "UC1 CBC disetujui 3 level"

# 3. Ditolak sistem (SHS)
post maker.jkt MAKER_CABANG $O/api/permohonan '{"pksId":1,"nik":"3273010101800009","namaTerjamin":"Budi Santoso","plafond":100000000,"tenorBulan":12,"marginPerTahun":0.10,"tanggalAkad":"2026-12-08","asalData":"BARU","kodeCabang":"JKT"}' \
 | jq -e '.status=="DITOLAK_SISTEM"' >/dev/null || fail "R05 tidak menolak"; ok "R05 SHS menolak"

# 4. Konfigurasi: koneksi IFG_ID → B
D=$(post admin.konfig ADMIN_KONFIGURASI "$O/api/koneksi/IFG_ID/draft" '{"url":"http://wiremock-ifgid:8080/b","timeoutMs":3000,"retry":2}' | jq -r .id)
post admin.konfig ADMIN_KONFIGURASI "$O/api/konfigurasi/draft/$D/submit" >/dev/null
post admin.konfig ADMIN_KONFIGURASI "$O/api/koneksi/draft/$D/test" | jq -e '.sukses==true' >/dev/null || fail "uji koneksi B"
post approver.konfig APPROVER_KONFIGURASI "$O/api/konfigurasi/draft/$D/approve" >/dev/null
P3=$(post maker.jkt MAKER_CABANG $O/api/permohonan '{"pksId":1,"nik":"3273015506910006","namaTerjamin":"Rina Marlina","plafond":50000000,"tenorBulan":12,"marginPerTahun":0.10,"tanggalAkad":"2026-12-08","asalData":"BARU","kodeCabang":"JKT"}')
echo "$P3" | jq -e '.cif|startswith("CIF-B-")' >/dev/null || fail "IFG_ID belum pindah ke B: $P3"; ok "IFG_ID runtime switch ke B"

# 5. Konfigurasi: ODS → ods_jamsyar
before=$(get maker.jkt MAKER_CABANG "$O/api/ods/nasabah?nik=3273011505850001" | jq -r .sumber)
D=$(post admin.konfig ADMIN_KONFIGURASI "$O/api/koneksi/ODS_SOURCE/draft" '{"url":"jdbc:postgresql://postgres:5432/ods_jamsyar","username":"onekafalah","secretRef":"ODS_PASSWORD","timeoutMs":5000,"retry":1}' | jq -r .id)
post admin.konfig ADMIN_KONFIGURASI "$O/api/konfigurasi/draft/$D/submit" >/dev/null
post admin.konfig ADMIN_KONFIGURASI "$O/api/koneksi/draft/$D/test" | jq -e '.sukses==true' >/dev/null || fail "uji ODS"
post approver.konfig APPROVER_KONFIGURASI "$O/api/konfigurasi/draft/$D/approve" >/dev/null
after=$(get maker.jkt MAKER_CABANG "$O/api/ods/nasabah?nik=3273011505850001" | jq -r .sumber)
[ "$before" != "$after" ] || fail "ODS tidak berpindah ($before)"; ok "ODS runtime switch $before → $after"

# 6. UC2 – klaim sertifikat migrasi
post maker.jkt MAKER_CABANG $K/api/klaim/validasi '{"nomorSertifikat":"SK/JKT/202411/000101","kolektibilitas":2,"hariTunggakan":95,"tanggalWanprestasi":"2026-12-03","outstandingPokok":240000000,"nilaiDiajukan":180000000}' \
 | jq -e '[.checklist[]|select(.kode=="K03")][0].lulus==false' >/dev/null || fail "K03 tidak gagal"
KL=$(post maker.jkt MAKER_CABANG $K/api/klaim '{"nomorSertifikat":"SK/JKT/202411/000101","kolektibilitas":3,"hariTunggakan":95,"tanggalWanprestasi":"2026-12-03","outstandingPokok":240000000,"nilaiDiajukan":180000000}')
echo "$KL" | jq -e '.status=="MENUNGGU_PERSETUJUAN" and .nilaiDisetujui==180000000' >/dev/null || fail "klaim: $KL"
for pair in "pemrakarsa.klaim PEMRAKARSA_KLAIM" "pemutus.cabang PEMUTUS_CABANG"; do
  set -- $pair; sleep 1
  TID=$(get "$1" "$2" "$K/api/tugas?role=$2" | jq -r --argjson id "$(echo "$KL" | jq .id)" '[.[]|select(.klaimId==$id)][0].taskId')
  [ "$TID" != "null" ] || fail "tugas klaim $2"
  post "$1" "$2" "$K/api/tugas/$TID/selesai" '{"keputusan":"SETUJU","catatan":"smoke"}' >/dev/null
done
get maker.jkt MAKER_CABANG "$K/api/klaim/$(echo "$KL" | jq .id)" | jq -e '.status=="DISETUJUI" and (.nomorSk|startswith("SKK/"))' >/dev/null || fail "klaim belum disetujui"
ok "UC2 klaim disetujui + SK"
echo "SEMUA LANGKAH LULUS"
