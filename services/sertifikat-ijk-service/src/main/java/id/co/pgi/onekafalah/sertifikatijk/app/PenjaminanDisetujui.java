package id.co.pgi.onekafalah.sertifikatijk.app;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.math.BigDecimal;

/** Field {@code data} event {@code penjaminan.disetujui} yang dipakai untuk tagihan (docs/02 §4); sisanya disimpan utuh. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record PenjaminanDisetujui(Long permohonanId, String nomorPermohonan, String asalData, Terjamin terjamin,
		BigDecimal ijk, BigDecimal biayaMeterai, BigDecimal biayaAdministrasi) {

	@JsonIgnoreProperties(ignoreUnknown = true)
	public record Terjamin(String nik, String nama, String cif) {
	}

	/** @throws IllegalArgumentException bila field wajib kosong */
	public void validasi() {
		if (permohonanId == null || nomorPermohonan == null || terjamin == null || terjamin.nik() == null
				|| terjamin.nama() == null || ijk == null) {
			throw new IllegalArgumentException(
					"data wajib: permohonanId, nomorPermohonan, terjamin.nik, terjamin.nama, ijk");
		}
	}
}
