package id.co.pgi.onekafalah.klaim.domain.klaim;

/**
 * Parameter klaim dari snapshot PKS di sertifikat ({@code sertifikat_ref.klaim_params}). Ambang K03–K05 dan format
 * nomor SK hanya dibaca dari sini – tidak ada angka di klaim.drl.
 */
public record KlaimParams(int minKolektibilitasKlaim, int minHariTunggakanKlaim, int daluwarsaKlaimHari,
		String formatNomorSkKlaim) {
}
