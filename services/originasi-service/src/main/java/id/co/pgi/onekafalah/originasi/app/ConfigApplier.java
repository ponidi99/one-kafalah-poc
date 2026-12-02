package id.co.pgi.onekafalah.originasi.app;

import id.co.pgi.onekafalah.originasi.domain.konfigurasi.KonfigurasiDraft;
import id.co.pgi.onekafalah.originasi.domain.konfigurasi.TipeKonfigurasi;
import java.time.OffsetDateTime;

/** Menerapkan draft yang disetujui ke tabel konfigurasi aktif. Satu implementasi per {@link TipeKonfigurasi}. */
public interface ConfigApplier {

	TipeKonfigurasi tipe();

	/** Dipanggil di dalam transaksi approve. Versi lama harus sudah NONAKTIF sebelum versi baru disimpan. */
	Hasil terapkan(KonfigurasiDraft draft, String disetujuiOleh, OffsetDateTime waktu);

	/**
	 * @param kode kode yang dikirim di event {@code config.changed} (pksId, proses, atau kode koneksi)
	 * @param sebelumJson snapshot konfigurasi aktif sebelum approve
	 * @param sesudahJson snapshot konfigurasi aktif sesudah approve
	 */
	record Hasil(String kode, int versi, String sebelumJson, String sesudahJson) {
	}
}
