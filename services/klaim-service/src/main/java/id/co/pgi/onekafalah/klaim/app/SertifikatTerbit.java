package id.co.pgi.onekafalah.klaim.app;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Field {@code data} event {@code sertifikat.terbit} (docs/02 §4) yang disimpan di {@code sertifikat_ref}.
 * {@code klaimParams} dibaca terpisah sebagai JSON mentah (snapshot PKS).
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record SertifikatTerbit(String nomorSertifikat, Long permohonanId, String nik, String nama, String kodeCabang,
		String asalData, BigDecimal nilaiPenjaminan, BigDecimal coverage, LocalDate tanggalMulai,
		LocalDate tanggalAkhir, String statusIjk) {

	public void validasi() {
		if (kosong(nomorSertifikat) || kosong(nik) || kosong(nama) || kosong(kodeCabang) || kosong(asalData)
				|| kosong(statusIjk) || nilaiPenjaminan == null || coverage == null || tanggalMulai == null
				|| tanggalAkhir == null) {
			throw new IllegalArgumentException("data sertifikat.terbit tidak lengkap: " + this);
		}
	}

	private static boolean kosong(String s) {
		return s == null || s.isBlank();
	}
}
