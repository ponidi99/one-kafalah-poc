-- URL Connection Registry untuk originasi-service yang dijalankan dari IDE lewat port-forward.
-- Dipakai oleh: bash scripts/ocp/registry-mode.sh local   (kembalikan dengan: registry-mode.sh cluster)
UPDATE connection_registry SET url = 'http://localhost:8091/a' WHERE kode = 'IFG_ID';
UPDATE connection_registry SET url = 'jdbc:postgresql://localhost:5432/ods_jpas' WHERE kode = 'ODS_SOURCE';
