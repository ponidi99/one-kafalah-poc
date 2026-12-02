package id.co.pgi.onekafalah.originasi.domain.integrasi;

/** Sistem luar tidak bisa dihubungi / menjawab gagal setelah semua percobaan. Dipetakan ke 502 problem+json. */
public class IntegrasiGagalException extends RuntimeException {

	private final String kodeKoneksi;

	public IntegrasiGagalException(String kodeKoneksi, String pesan) {
		super(pesan);
		this.kodeKoneksi = kodeKoneksi;
	}

	public String getKodeKoneksi() {
		return kodeKoneksi;
	}
}
