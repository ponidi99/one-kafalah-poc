package id.co.pgi.onekafalah.klaim.infra.pdf;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Isi SK Klaim (snapshot klaim + sertifikat + riwayat persetujuan) yang dirender {@link SkKlaimPdfRenderer}. */
public record SkKlaimData(String nomorSk, String nomorKlaim, String nomorSertifikat, String namaTerjamin, String nik,
		String kodeCabang, String asalData, int kolektibilitas, int hariTunggakan, LocalDate tanggalWanprestasi,
		BigDecimal outstandingPokok, BigDecimal coverage, BigDecimal nilaiPenjaminan, BigDecimal nilaiDiajukan,
		BigDecimal nilaiDisetujui, LocalDate tanggalSk, List<Persetujuan> persetujuan) {

	public record Persetujuan(int level, String jabatan, String keputusan, String diputusOleh) {
	}
}
