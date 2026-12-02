package id.co.pgi.onekafalah.originasi.domain.koneksi;

/** Snapshot koneksi aktif yang dipakai client runtime (tanpa secret). Disimpan di cache sampai config.changed. */
public record KoneksiAktif(String kode, String tipe, String url, String username, String secretRef, int timeoutMs,
		int retry, int versi) {

	public static KoneksiAktif dari(Koneksi k) {
		return new KoneksiAktif(k.getKode(), k.getTipe(), k.getUrl(), k.getUsername(), k.getSecretRef(),
				k.getTimeoutMs(), k.getRetry(), k.getVersi());
	}
}
