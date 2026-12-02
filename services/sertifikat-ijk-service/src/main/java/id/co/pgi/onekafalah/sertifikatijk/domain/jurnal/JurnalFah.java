package id.co.pgi.onekafalah.sertifikatijk.domain.jurnal;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Isi {@code data} event jurnal ke topic FAH aktif (docs/02 §4). Selalu seimbang: satu baris D dan satu baris K. */
public record JurnalFah(JenisTransaksi jenisTransaksi, String referensi, LocalDate tanggal, String asalData,
		List<Baris> baris) {

	public record Baris(String coa, String namaAkun, String posisi, BigDecimal jumlah) {
	}

	public static JurnalFah dua(JenisTransaksi jenis, String referensi, LocalDate tanggal, String asalData,
			CoaProperties.Pasangan coa, BigDecimal jumlah) {
		return new JurnalFah(jenis, referensi, tanggal, asalData,
				List.of(new Baris(coa.debit().kode(), coa.debit().nama(), "D", jumlah),
						new Baris(coa.kredit().kode(), coa.kredit().nama(), "K", jumlah)));
	}
}
