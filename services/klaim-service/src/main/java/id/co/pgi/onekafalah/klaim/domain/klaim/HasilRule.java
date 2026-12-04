package id.co.pgi.onekafalah.klaim.domain.klaim;

/** Satu baris checklist validasi klaim (K01–K06). */
public record HasilRule(String kode, boolean lulus, String pesan) {
}
