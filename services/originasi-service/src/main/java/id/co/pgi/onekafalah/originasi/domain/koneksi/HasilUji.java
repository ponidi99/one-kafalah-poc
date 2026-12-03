package id.co.pgi.onekafalah.originasi.domain.koneksi;

import java.time.OffsetDateTime;

/** Hasil test koneksi (docs/02 §5), disimpan di {@code konfigurasi_draft.hasil_uji}. Tidak pernah memuat password. */
public record HasilUji(boolean sukses, long latencyMs, String pesan, OffsetDateTime diujiPada) {
}
