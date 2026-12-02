package id.co.pgi.onekafalah.sertifikatijk.domain.ijk;

import java.math.BigDecimal;
import java.util.List;

/** Hasil perhitungan IJK; semua nominal dalam rupiah utuh. Bentuknya = respons {@code POST /api/ijk/hitung}. */
public record IjkResult(BigDecimal nilaiPenjaminan, BigDecimal ijk, BigDecimal biayaMeterai,
		BigDecimal biayaAdministrasi, BigDecimal serviceCharge, List<JadwalBulan> jadwal) {

	/** Satu baris jadwal IJK per bulan (nilai dibulatkan ke rupiah untuk tampilan). */
	public record JadwalBulan(int bulan, BigDecimal outstandingAwal, BigDecimal ijkBulan) {
	}
}
