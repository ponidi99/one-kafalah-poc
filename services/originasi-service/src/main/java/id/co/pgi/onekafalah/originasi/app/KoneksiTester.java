package id.co.pgi.onekafalah.originasi.app;

import id.co.pgi.onekafalah.originasi.domain.koneksi.HasilUji;
import id.co.pgi.onekafalah.originasi.domain.koneksi.KoneksiAktif;

/**
 * Test koneksi per tipe (docs/01 §6.3): REST → {@code GET {url}/health}; DATABASE → buka koneksi + {@code select 1};
 * KAFKA_TOPIC → describe, buat topic bila belum ada. Tidak pernah melempar exception: kegagalan = {@code sukses=false}.
 */
public interface KoneksiTester {

	HasilUji uji(KoneksiAktif koneksi);
}
