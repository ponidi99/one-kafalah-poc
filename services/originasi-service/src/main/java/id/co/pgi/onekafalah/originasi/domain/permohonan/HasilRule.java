package id.co.pgi.onekafalah.originasi.domain.permohonan;

/** Hasil satu aturan R01–R06 (docs/01 §5.3), disimpan di {@code permohonan.hasil_rules}. */
public record HasilRule(String kode, boolean lulus, String pesan) {
}
