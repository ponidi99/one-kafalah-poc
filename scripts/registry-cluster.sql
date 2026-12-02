-- Kembalikan URL Connection Registry ke hostname Service OpenShift (nilai seed V2).
-- Dipakai oleh: bash scripts/ocp/registry-mode.sh cluster
UPDATE connection_registry SET url = 'http://wiremock-ifgid:8080/a' WHERE kode = 'IFG_ID';
UPDATE connection_registry SET url = 'jdbc:postgresql://postgres:5432/ods_jpas' WHERE kode = 'ODS_SOURCE';
