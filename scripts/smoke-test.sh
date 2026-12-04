#!/usr/bin/env bash
# Uji end-to-end alur demo (docs/05) lewat API – butuh curl + jq. Keluar dengan kode ≠ 0 bila ada langkah gagal.
# Jalankan setelah reset:  bash scripts/reset-demo.sh && bash scripts/smoke-test.sh
#   OCP_NS=onekafalah-demo bash scripts/smoke-test.sh                 # project demo
#   O=http://localhost:8081 S=... K=... bash scripts/smoke-test.sh    # service yang dijalankan dari IDE
# Urutan = naskah demo: UC1 CAC → IJK & sertifikat → UC1 CBC → ditolak sistem → PKS → matriks → UC2 → IFG_ID → ODS.
# Langkah yang menunggu event Kafka memakai polling (maks $POLL_MAX detik), bukan sleep tetap.
# Data dan konfigurasi dev ikut berubah (PKS v2, matriks v2, IFG_ID=/b, ODS=ods_jamsyar): akhiri dengan reset-demo.
# Kompatibel dengan bash 3.2 (macOS) dan Git Bash.
set -euo pipefail
command -v jq >/dev/null || { echo "jq belum terpasang"; exit 1; }
FROM_OCP=0
if [ -z "${O:-}" ]; then source "$(dirname "$0")/ocp/urls.sh" "${OCP_NS:-onekafalah-dev}" >/dev/null; FROM_OCP=1; fi
: "${O:?URL originasi kosong}" "${S:?URL sertifikat-ijk kosong}" "${K:?URL klaim kosong}"
POLL_MAX=${POLL_MAX:-15}
RUN_ID="smoke-$(date +%H%M%S)-$$"
TGL_AKAD=${TGL_AKAD:-2026-12-08}
TGL_WANPRESTASI=${TGL_WANPRESTASI:-$(date -v-1d +%F 2>/dev/null || date -d yesterday +%F)}
WARN=0
FAH_EXPECT=""   # jurnal yang dicek langsung di Kafka pada langkah 10 ("JENIS|REFERENSI" per baris)
START=$(date +%s)

ok()   { echo "  ✔ $*"; }
warn() { echo "  ⚠ $*"; WARN=$((WARN + 1)); }
fail() { echo "  ✘ $*"; echo "GAGAL (correlation id berawalan $RUN_ID)"; exit 1; }
step() { echo "== $*"; }

# req METHOD USER ROLES URL [BODY] → isi BODY dan CODE (tanpa curl -f, agar body error RFC 7807 bisa ditampilkan)
req() {
  local m=$1 u=$2 r=$3 url=$4 b=${5:-} out
  if [ -n "$b" ]; then
    out=$(curl ${CURL_OPTS:-} -sS -w $'\n%{http_code}' -X "$m" -H "X-User: $u" -H "X-Roles: $r" \
      -H "X-Correlation-Id: $RUN_ID-$RANDOM" -H "Content-Type: application/json" -d "$b" "$url") || fail "curl $m $url"
  else
    out=$(curl ${CURL_OPTS:-} -sS -w $'\n%{http_code}' -X "$m" -H "X-User: $u" -H "X-Roles: $r" \
      -H "X-Correlation-Id: $RUN_ID-$RANDOM" "$url") || fail "curl $m $url"
  fi
  CODE=${out##*$'\n'}; BODY=${out%$'\n'*}
}
# call = req + wajib kode tertentu (default 2xx)
call() { local want=${WANT:-2}; req "$@"; case "$CODE" in "$want"*) ;; *) fail "$1 $4 → HTTP $CODE: $(echo "$BODY" | head -c 400)";; esac; }
# expect JQ_FILTER PESAN → filter jq atas BODY harus true
expect() { echo "$BODY" | jq -e "$1" >/dev/null 2>&1 || fail "$2: $(echo "$BODY" | head -c 600)"; }
# poll PESAN JQ_FILTER METHOD USER ROLES URL → ulangi GET sampai filter true (maks POLL_MAX detik); BODY = respons terakhir
poll() {
  local msg=$1 f=$2; shift 2
  local t0; t0=$(date +%s)
  while :; do
    req "$@"
    if [ "${CODE:0:1}" = 2 ] && echo "$BODY" | jq -e "$f" >/dev/null 2>&1; then
      POLL_SEC=$(( $(date +%s) - t0 )); return 0
    fi
    [ $(( $(date +%s) - t0 )) -ge "$POLL_MAX" ] && fail "$msg (tidak muncul dalam ${POLL_MAX} s): $(echo "$BODY" | head -c 400)"
    sleep 0.5
  done
}
permohonan() { # pksId nik nama plafond tenor margin(kosong = tanpa margin)
  local m=""; [ -n "$6" ] && m=",\"marginPerTahun\":$6"
  echo "{\"pksId\":$1,\"nik\":\"$2\",\"namaTerjamin\":\"$3\",\"plafond\":$4,\"tenorBulan\":$5$m,\"tanggalAkad\":\"$TGL_AKAD\",\"asalData\":\"BARU\",\"kodeCabang\":\"JKT\"}"
}
uri() { jq -rn --arg v "$1" '$v|@uri'; }
# is_pdf URL → true bila respons 200 dan diawali %PDF (file sementara, tanpa memotong pipe curl)
is_pdf() {
  local f; f=$(mktemp "${TMPDIR:-/tmp}/smoke-pdf.XXXXXX")
  curl ${CURL_OPTS:-} -fsS -o "$f" "$1" || { rm -f "$f"; return 1; }
  [ "$(head -c 4 "$f")" = "%PDF" ]; local rc=$?; rm -f "$f"; return $rc
}
# setujui_permohonan PERMOHONAN_ID "user ROLE" ... → putuskan SETUJU berurutan; tiap tugas ditunggu dengan polling
setujui_permohonan() {
  local id=$1; shift
  for pair in "$@"; do
    set -- $pair
    poll "tugas $2 untuk permohonan $id" "any(.[]; .permohonanId==$id)" GET "$1" "$2" "$O/api/tugas?role=$2"
    local tid; tid=$(echo "$BODY" | jq -r "[.[]|select(.permohonanId==$id)][0].taskId")
    call POST "$1" "$2" "$O/api/tugas/$tid/selesai" '{"keputusan":"SETUJU","catatan":"smoke"}'
  done
}
# bayar_dan_terbit PERMOHONAN_ID NOMOR_PERMOHONAN → NOMOR (sertifikat)
bayar_dan_terbit() {
  local id=$1 nomor=$2
  poll "tagihan IJK untuk $nomor (event penjaminan.disetujui)" "any(.[]; .permohonanId==$id and .status==\"BELUM_BAYAR\")" \
    GET maker.jkt MAKER_CABANG "$S/api/tagihan-ijk?status=BELUM_BAYAR"
  ok "tagihan IJK terbentuk dari penjaminan.disetujui (${POLL_SEC} s)"
  local t; t=$(echo "$BODY" | jq -r "[.[]|select(.permohonanId==$id)][0].id")
  call POST maker.jkt MAKER_CABANG "$S/api/tagihan-ijk/$t/bayar"
  expect '.status=="LUNAS" and (.nomorSertifikat|test("^SK/JKT/[0-9]{6}/[0-9]{6}$"))' "bayar tagihan $t"
  NOMOR=$(echo "$BODY" | jq -r .nomorSertifikat)
  WANT=409 call POST maker.jkt MAKER_CABANG "$S/api/tagihan-ijk/$t/bayar"   # bayar ulang ditolak (idempoten)
  call GET maker.jkt MAKER_CABANG "$S/api/sertifikat/detail?nomor=$(uri "$NOMOR")"
  echo "$BODY" | jq -e --arg n "$NOMOR" '.nomor==$n and .statusIjk=="LUNAS" and (.klaimParams|type=="object")' >/dev/null \
    || fail "detail sertifikat $NOMOR: $(echo "$BODY" | head -c 400)"
  is_pdf "$S/api/sertifikat/pdf?nomor=$(uri "$NOMOR")" || fail "PDF sertifikat $NOMOR"
  ok "sertifikat $NOMOR terbit, bayar ulang 409, PDF valid"
  poll "sertifikat $NOMOR di klaim-service (event sertifikat.terbit)" ".[0].nomor==\"$NOMOR\" and .[0].status==\"AKTIF\"" \
    GET maker.jkt MAKER_CABANG "$K/api/sertifikat-ref?nomor=$(uri "$NOMOR")"
  ok "klaim-service menerima sertifikat.terbit (${POLL_SEC} s)"
}
# jurnal_fah_sertifikat REFERENSI JENIS → cek event jurnal di outbox sertifikat-ijk (endpoint belum ada → cek Kafka, langkah 10)
jurnal_fah_sertifikat() {
  req GET maker.jkt MAKER_CABANG "$S/api/outbox"
  if [ "$CODE" = 404 ] || [ "$CODE" = 405 ]; then   # endpoint belum ada (docs/02 §2): dicek langsung di Kafka, langkah 10
    FAH_EXPECT="$FAH_EXPECT$2|$1"$'\n'
    return
  fi
  poll "jurnal $2 $1 di outbox sertifikat-ijk" "any(.[]; .data.referensi==\"$1\" and .data.jenisTransaksi==\"$2\")" \
    GET maker.jkt MAKER_CABANG "$S/api/outbox"
  ok "jurnal $2 $1 terkirim ke $(echo "$BODY" | jq -r "[.[]|select(.data.referensi==\"$1\" and .data.jenisTransaksi==\"$2\")][0].topic")"
}
# koneksi_draft KODE BODY_DRAFT → DRAFT_ID (draft dibuat + submit)
koneksi_draft() {
  call POST admin.konfig ADMIN_KONFIGURASI "$O/api/koneksi/$1/draft" "$2"; DRAFT_ID=$(echo "$BODY" | jq -r .id)
  call POST admin.konfig ADMIN_KONFIGURASI "$O/api/konfigurasi/draft/$DRAFT_ID/submit"
}

echo "Smoke test One Kafalah – $RUN_ID"
echo "  O=$O"; echo "  S=$S"; echo "  K=$K"

step "0. Kesehatan"
for u in "$O" "$S" "$K"; do
  call GET - - "$u/actuator/health"; expect '.status=="UP"' "health $u"
done
ok "originasi, sertifikat-ijk, klaim UP"
if [ -n "${F:-}" ]; then
  [ "$(curl ${CURL_OPTS:-} -s -o /dev/null -w '%{http_code}' "$F/penjaminan")" = 200 ] && ok "portal $F/penjaminan 200" \
    || fail "portal $F/penjaminan (refresh sub-halaman)"
fi
call GET maker.jkt MAKER_CABANG "$O/api/permohonan"
[ "$(echo "$BODY" | jq length)" = 0 ] || warn "data permohonan tidak kosong – jalankan scripts/reset-demo.sh dulu agar nomor sesuai naskah"

step "1. UC1 – CAC (Kasus A, mitra)"
call POST mitra.bsn MITRA "$O/api/permohonan/preview" "$(permohonan 1 3273011505850001 "Ahmad Fauzi" 300000000 24 0.10)"
expect '.jenis=="CAC" and .nilaiPenjaminan==225000000 and (.ijk>=4836519 and .ijk<=4836521) and .serviceCharge==.ijk+60000' "preview Kasus A"
call POST mitra.bsn MITRA "$O/api/permohonan" "$(permohonan 1 3273011505850001 "Ahmad Fauzi" 300000000 24 0.10)"
expect '.jenis=="CAC" and .status=="DISETUJUI" and (.ijk>=4836519 and .ijk<=4836521) and (.cif|startswith("CIF-A-")) and ([.hasilRules[].kode]==["R01","R02","R03","R04","R05","R06"]) and all(.hasilRules[]; .lulus)' "UC1 CAC"
A_ID=$(echo "$BODY" | jq .id); A_NOMOR=$(echo "$BODY" | jq -r .nomor)
echo "$A_NOMOR" | grep -qE '^PRM/JKT/[0-9]{4}/[0-9]{6}$' || fail "format nomor permohonan $A_NOMOR"
ok "$A_NOMOR CAC DISETUJUI, IJK $(echo "$BODY" | jq .ijk), CIF $(echo "$BODY" | jq -r .cif), R01–R06 lulus"

step "2. UC1 – IJK & sertifikat (Kasus A)"
bayar_dan_terbit "$A_ID" "$A_NOMOR"; A_SERT=$NOMOR
jurnal_fah_sertifikat "$A_NOMOR" PIUTANG_IJK
jurnal_fah_sertifikat "$A_SERT" PENERIMAAN_IJK

step "3. UC1 – CBC (Kasus B, 3 level)"
call POST maker.jkt MAKER_CABANG "$O/api/permohonan" "$(permohonan 1 3273012003900002 "Siti Rahmawati" 1200000000 36 0.10)"
expect '.jenis=="CBC" and .status=="MENUNGGU_PERSETUJUAN" and .nilaiPenjaminan==900000000' "UC1 CBC"
B_ID=$(echo "$BODY" | jq .id); B_NOMOR=$(echo "$BODY" | jq -r .nomor); B_IJK=$(echo "$BODY" | jq .ijk)
poll "tugas CHECKER_CABANG untuk $B_NOMOR" "any(.[]; .permohonanId==$B_ID)" GET checker.jkt CHECKER_CABANG "$O/api/tugas?role=CHECKER_CABANG"
B_TASK=$(echo "$BODY" | jq -r "[.[]|select(.permohonanId==$B_ID)][0].taskId")
WANT=403 call POST kacab.jkt KEPALA_CABANG "$O/api/tugas/$B_TASK/selesai" '{"keputusan":"SETUJU","catatan":"bukan giliran"}'
ok "tugas level 1 tidak bisa diputus Kepala Cabang (403)"
setujui_permohonan "$B_ID" "checker.jkt CHECKER_CABANG" "kacab.jkt KEPALA_CABANG" "kawil.jabar KEPALA_WILAYAH"
call GET maker.jkt MAKER_CABANG "$O/api/permohonan/$B_ID"
expect '.status=="DISETUJUI" and ([.riwayatPersetujuan[].jabatan]==["CHECKER_CABANG","KEPALA_CABANG","KEPALA_WILAYAH"])' "CBC setelah 3 level"
call GET maker.jkt MAKER_CABANG "$O/api/audit?entitas=PERMOHONAN&entitasId=$B_ID"
expect '[.[].aksi]|(index("SUBMIT")!=null) and (map(select(.=="PERSETUJUAN_SETUJU"))|length==3)' "audit persetujuan $B_NOMOR"
ok "$B_NOMOR checker → kacab → kawil DISETUJUI, audit SUBMIT + 3 keputusan"
bayar_dan_terbit "$B_ID" "$B_NOMOR"

step "4. Ditolak sistem (Kasus C, R05 SHS)"
call POST maker.jkt MAKER_CABANG "$O/api/permohonan" "$(permohonan 1 3273010101800009 "Budi Santoso" 100000000 12 0.10)"
expect '.status=="DITOLAK_SISTEM" and ([.hasilRules[]|select(.kode=="R05")][0].lulus==false)' "R05"
C_ID=$(echo "$BODY" | jq .id)
call GET maker.jkt MAKER_CABANG "$S/api/tagihan-ijk"
expect "all(.[]; .permohonanId!=$C_ID)" "tagihan untuk permohonan ditolak"
ok "Budi Santoso DITOLAK_SISTEM (R05), tanpa tagihan"

step "5. Konfigurasi PKS-001 v2 (tarif 1,25%, batas CAC 1,5 M)"
call POST maker.jkt MAKER_CABANG "$O/api/permohonan/preview" "$(permohonan 1 3273012003900002 "Siti Rahmawati" 1200000000 36 0.10)"
expect '.jenis=="CBC"' "preview Kasus B sebelum perubahan PKS"; V_AWAL=$(echo "$BODY" | jq .pksVersi)
WANT=403 call POST maker.jkt MAKER_CABANG "$O/api/pks/1/draft" '{"params":{"tarifIjkPerTahun":0.0125},"berlakuMulai":"'"$TGL_AKAD"'"}'
call POST admin.konfig ADMIN_KONFIGURASI "$O/api/pks/1/draft" \
  '{"params":{"tarifIjkPerTahun":0.0125,"batasPlafonCac":1500000000},"berlakuMulai":"'"$TGL_AKAD"'","catatan":"smoke: tarif 1,25%, CAC 1,5 M"}'
PKS_DRAFT=$(echo "$BODY" | jq -r .id)
WANT=409 call POST approver.konfig APPROVER_KONFIGURASI "$O/api/konfigurasi/draft/$PKS_DRAFT/approve"
call POST admin.konfig ADMIN_KONFIGURASI "$O/api/konfigurasi/draft/$PKS_DRAFT/submit"
WANT=403 call POST admin.konfig "ADMIN_KONFIGURASI,APPROVER_KONFIGURASI" "$O/api/konfigurasi/draft/$PKS_DRAFT/approve"
ok "maker-checker: maker cabang 403, approve sebelum submit 409, approve oleh pembuat 403"
call GET approver.konfig APPROVER_KONFIGURASI "$O/api/konfigurasi/draft/$PKS_DRAFT"
expect '.sebelum.params.tarifIjkPerTahun==0.015 and .payload.params.tarifIjkPerTahun==0.0125' "diff draft PKS"
call POST approver.konfig APPROVER_KONFIGURASI "$O/api/konfigurasi/draft/$PKS_DRAFT/approve"
call POST maker.jkt MAKER_CABANG "$O/api/permohonan/preview" "$(permohonan 1 3273012003900002 "Siti Rahmawati" 1200000000 36 0.10)"
expect ".jenis==\"CAC\" and .pksVersi==$((V_AWAL + 1)) and .ijk<$B_IJK and (.ijk>=24242810 and .ijk<=24242813)" "preview Kasus B setelah PKS v2"
ok "Kasus B kini CAC, IJK $B_IJK → $(echo "$BODY" | jq .ijk), PKS v$(echo "$BODY" | jq .pksVersi)"
call GET maker.jkt MAKER_CABANG "$O/api/pks/1"
expect '(.riwayatVersi|length)>=2' "riwayat versi PKS-001"
call GET maker.jkt MAKER_CABANG "$O/api/permohonan/$B_ID"
expect ".pksVersi==$V_AWAL" "permohonan lama tetap di versi lama"
ok "versi lama tersimpan; permohonan $B_NOMOR tetap v$V_AWAL"

step "6. Matriks kewenangan (Kepala Wilayah 750 jt → 150 jt, Kasus D)"
call GET maker.jkt MAKER_CABANG "$O/api/matriks/levels?proses=PENJAMINAN&nilai=300000000"
expect 'length==2' "levels 300 jt sebelum perubahan"
call POST admin.konfig ADMIN_KONFIGURASI "$O/api/matriks/draft" \
  '{"proses":"PENJAMINAN","baris":[{"level":3,"jabatan":"KEPALA_WILAYAH","nilaiMin":150000000}],"catatan":"smoke: Kawil 150 jt"}'
M_DRAFT=$(echo "$BODY" | jq -r .id)
call POST admin.konfig ADMIN_KONFIGURASI "$O/api/konfigurasi/draft/$M_DRAFT/submit"
call POST approver.konfig APPROVER_KONFIGURASI "$O/api/konfigurasi/draft/$M_DRAFT/approve"
call GET maker.jkt MAKER_CABANG "$O/api/matriks/levels?proses=PENJAMINAN&nilai=300000000"
expect 'length==3 and .[2].jabatan=="KEPALA_WILAYAH"' "levels 300 jt setelah perubahan"
call POST maker.jkt MAKER_CABANG "$O/api/permohonan" "$(permohonan 2 3273010607880003 "CV Berkah Konstruksi" 300000000 12 "")"
expect '.jenis=="CBC" and .status=="MENUNGGU_PERSETUJUAN" and .nilaiPenjaminan==300000000' "Kasus D"
D_ID=$(echo "$BODY" | jq .id); D_NOMOR=$(echo "$BODY" | jq -r .nomor)
setujui_permohonan "$D_ID" "checker.jkt CHECKER_CABANG" "kacab.jkt KEPALA_CABANG" "kawil.jabar KEPALA_WILAYAH"
call GET maker.jkt MAKER_CABANG "$O/api/permohonan/$D_ID"
expect '.status=="DISETUJUI" and (.riwayatPersetujuan|length==3)' "Kasus D 3 level"
ok "$D_NOMOR (PKS-002, 300 jt) kini 3 level: checker → kacab → kawil DISETUJUI"

step "7. UC2 – Klaim sertifikat migrasi SK/JKT/202411/000101"
KLAIM='{"nomorSertifikat":"SK/JKT/202411/000101","kolektibilitas":KOL,"hariTunggakan":95,"tanggalWanprestasi":"'"$TGL_WANPRESTASI"'","outstandingPokok":240000000,"nilaiDiajukan":180000000}'
call POST maker.jkt MAKER_CABANG "$K/api/klaim/validasi" "${KLAIM/KOL/2}"
expect '.lulus==false and ([.checklist[]|select(.kode=="K03")][0].lulus==false) and ([.checklist[].kode]==["K01","K02","K03","K04","K05","K06"])' "validasi kolek 2"
call POST maker.jkt MAKER_CABANG "$K/api/klaim/validasi" "${KLAIM/KOL/3}"
expect '.lulus==true and .nilaiDisetujui==180000000' "validasi kolek 3"
ok "kolek 2 → K03 gagal; kolek 3, 95 hari → lulus 180 jt"
call POST maker.jkt MAKER_CABANG "$K/api/klaim" "${KLAIM/KOL/3}"
expect '.status=="MENUNGGU_PERSETUJUAN" and .nilaiDisetujui==180000000' "ajukan klaim"
KL_ID=$(echo "$BODY" | jq .id); KL_NOMOR=$(echo "$BODY" | jq -r .nomor)
WANT=409 call POST maker.jkt MAKER_CABANG "$K/api/klaim" "${KLAIM/KOL/3}"
for pair in "pemrakarsa.klaim PEMRAKARSA_KLAIM" "pemutus.cabang PEMUTUS_CABANG"; do
  set -- $pair
  poll "tugas klaim $2" "any(.[]; .klaimId==$KL_ID)" GET "$1" "$2" "$K/api/tugas?role=$2"
  TID=$(echo "$BODY" | jq -r "[.[]|select(.klaimId==$KL_ID)][0].taskId")
  call POST "$1" "$2" "$K/api/tugas/$TID/selesai" '{"keputusan":"SETUJU","catatan":"smoke"}'
done
call GET maker.jkt MAKER_CABANG "$K/api/klaim/$KL_ID"
expect '.status=="DISETUJUI" and (.nomorSk|test("^SKK/JKT/[0-9]{4}/[0-9]{5}$")) and (.riwayatPersetujuan|length==2)' "klaim disetujui"
KL_SK=$(echo "$BODY" | jq -r .nomorSk)
is_pdf "$K/api/klaim/$KL_ID/sk-pdf" || fail "PDF SK klaim"
poll "jurnal UTANG_KLAIM $KL_NOMOR di outbox klaim" \
  "any(.[]; .data.referensi==\"$KL_NOMOR\" and .data.jenisTransaksi==\"UTANG_KLAIM\" and (.data.baris|map(.jumlah)|all(.==180000000)))" \
  GET maker.jkt MAKER_CABANG "$K/api/outbox"
FAH_EXPECT="${FAH_EXPECT}UTANG_KLAIM|$KL_NOMOR"$'\n'
ok "UTANG_KLAIM 180 jt terkirim ke $(echo "$BODY" | jq -r "[.[]|select(.data.referensi==\"$KL_NOMOR\")][0].topic") (${POLL_SEC} s)"
call GET maker.jkt MAKER_CABANG "$K/api/sertifikat-ref?nomor=$(uri SK/JKT/202411/000101)"
expect '.[0].status=="KLAIM"' "status sertifikat setelah klaim"
ok "$KL_NOMOR pemrakarsa → pemutus DISETUJUI, $KL_SK + PDF, sertifikat → KLAIM, klaim ganda 409"

step "8. Connection Registry – IFG_ID A → B (runtime)"
koneksi_draft IFG_ID '{"url":"http://wiremock-ifgid:8080/salah","timeoutMs":2000,"retry":0}'
call POST admin.konfig ADMIN_KONFIGURASI "$O/api/koneksi/draft/$DRAFT_ID/test"; expect '.sukses==false' "uji URL salah"
WANT=409 call POST approver.konfig APPROVER_KONFIGURASI "$O/api/konfigurasi/draft/$DRAFT_ID/approve"
call POST approver.konfig APPROVER_KONFIGURASI "$O/api/konfigurasi/draft/$DRAFT_ID/reject" '{"catatan":"smoke: URL salah"}'
ok "URL salah: uji GAGAL, approve terkunci (409), draft ditolak"
koneksi_draft IFG_ID '{"url":"http://wiremock-ifgid:8080/b","timeoutMs":3000,"retry":2}'
call POST admin.konfig ADMIN_KONFIGURASI "$O/api/koneksi/draft/$DRAFT_ID/test"; expect '.sukses==true' "uji IFG_ID /b"
call POST approver.konfig APPROVER_KONFIGURASI "$O/api/konfigurasi/draft/$DRAFT_ID/approve"
call POST maker.jkt MAKER_CABANG "$O/api/permohonan" "$(permohonan 1 3273015506910006 "Rina Marlina" 50000000 12 0.10)"
expect '(.cif|startswith("CIF-B-")) and .cifSumber=="IFG-ID-B"' "IFG_ID belum pindah ke B"
call GET maker.jkt MAKER_CABANG "$O/api/integration-log?kode=IFG_ID&limit=1"
expect '.[0].endpoint|test("/b/")' "integration log IFG_ID"
ok "CIF kini $(echo "$BODY" | jq -r '.[0].endpoint') → CIF-B tanpa restart; integration log mencatat endpoint baru"

step "9. Connection Registry – ODS ods_jpas → ods_jamsyar"
call GET maker.jkt MAKER_CABANG "$O/api/ods/nasabah?nik=3273011505850001"; expect '.sumber=="ods_jpas" and (.data|length)>=1' "ODS awal"
koneksi_draft ODS_SOURCE '{"url":"jdbc:postgresql://postgres:5432/ods_jamsyar","username":"onekafalah","secretRef":"ODS_PASSWORD","timeoutMs":5000,"retry":1}'
call POST admin.konfig ADMIN_KONFIGURASI "$O/api/koneksi/draft/$DRAFT_ID/test"; expect '.sukses==true' "uji ODS"
call POST approver.konfig APPROVER_KONFIGURASI "$O/api/konfigurasi/draft/$DRAFT_ID/approve"
call GET maker.jkt MAKER_CABANG "$O/api/ods/nasabah?nik=3273011505850001"; expect '.sumber=="ods_jamsyar" and (.data|length)>=1' "ODS setelah approve"
call GET maker.jkt MAKER_CABANG "$O/api/audit?entitas=KONEKSI&aksi=APPROVE&size=5"
expect 'length>=2 and all(.[]; .user=="approver.konfig")' "audit approve koneksi"
ok "ODS ods_jpas → ods_jamsyar seketika; audit approve tercatat"

step "10. Event di Kafka (topic FAH aktif + config.changed, correlation id $RUN_ID)"
# Event sudah dipublikasikan outbox (1 s) jauh sebelum langkah ini; cukup satu kali baca dari awal topic per topic.
# Pesan dari run lain (nomor sama setelah reset) disaring lewat correlation id run ini.
if [ "$FROM_OCP" = 1 ] && command -v oc >/dev/null && oc get deploy/kafka -n "${OCP_NS:-onekafalah-dev}" >/dev/null 2>&1; then
  kafka_baca() { oc exec deploy/kafka -n "${OCP_NS:-onekafalah-dev}" -- /opt/kafka/bin/kafka-console-consumer.sh \
    --bootstrap-server localhost:9092 --topic "$1" --from-beginning --timeout-ms 10000 2>/dev/null \
    | jq -c --arg r "$RUN_ID" 'select((.correlationId // "")|startswith($r))' 2>/dev/null || true; }
  call GET maker.jkt MAKER_CABANG "$O/api/koneksi/FAH_TOPIC/aktif"; FAH_TOPIC=$(echo "$BODY" | jq -r .url)
  FAH_MSG=$(kafka_baca "$FAH_TOPIC")
  while IFS='|' read -r jenis ref; do
    [ -n "$jenis" ] || continue
    echo "$FAH_MSG" | jq -e --arg j "$jenis" --arg r "$ref" 'select(.data.jenisTransaksi==$j and .data.referensi==$r)
      | (.data.baris|length==2) and ([.data.baris[].posisi]|sort==["D","K"]) and (.data.baris[0].jumlah==.data.baris[1].jumlah)' \
      >/dev/null 2>&1 || fail "jurnal $jenis $ref tidak ada di topic $FAH_TOPIC"
    ok "$FAH_TOPIC: $jenis $ref (D = K)"
  done <<< "$FAH_EXPECT"
  CFG_MSG=$(kafka_baca config.changed)
  for k in "PKS 1" "MATRIKS PENJAMINAN" "KONEKSI IFG_ID" "KONEKSI ODS_SOURCE"; do
    set -- $k
    echo "$CFG_MSG" | jq -e --arg t "$1" --arg k "$2" 'select(.data.tipe==$t and .data.kode==$k)' >/dev/null 2>&1 \
      || fail "config.changed $1:$2 tidak ada"
  done
  ok "config.changed: PKS 1, MATRIKS PENJAMINAN, KONEKSI IFG_ID, KONEKSI ODS_SOURCE"
else
  [ -n "$FAH_EXPECT" ] && warn "Kafka tidak dicek (bukan mode OpenShift): $(echo "$FAH_EXPECT" | grep -c .) jurnal sertifikat-ijk hanya terlihat di Kafka Console"
fi

echo
echo "SEMUA LANGKAH LULUS dalam $(( $(date +%s) - START )) s ($WARN peringatan) – $RUN_ID"
echo "Konfigurasi dev kini berubah (PKS-001 v2, matriks v2, IFG_ID /b, ODS ods_jamsyar): jalankan scripts/reset-demo.sh."
