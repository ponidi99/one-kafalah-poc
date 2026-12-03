package id.co.pgi.onekafalah.sertifikatijk.infra.pdf;

import static org.assertj.core.api.Assertions.assertThat;

import id.co.pgi.onekafalah.sertifikatijk.domain.sertifikat.Sertifikat;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Template JRXML 7 harus terkompilasi dan menghasilkan PDF dengan font DejaVu ter-embed (tanpa Spring/DB). */
class SertifikatPdfRendererTest {

	static Sertifikat contoh() {
		return new Sertifikat("SK/JKT/202612/000001", 7L, 12L, "PRM/JKT/2026/000012", 1L, 1, "PKS-001",
				"Bank Syariah Nusantara (dummy)", "JKT", "BARU",
				new Sertifikat.Terjamin("3273011505850001", "Ahmad Fauzi", "CIF-A-20261208-0012"),
				new BigDecimal("300000000.00"), new BigDecimal("0.7500"), new BigDecimal("225000000.00"), 24,
				LocalDate.of(2026, 12, 8), LocalDate.of(2028, 12, 8), new BigDecimal("4836520.00"), "{}",
				OffsetDateTime.parse("2026-12-08T09:35:00+07:00"));
	}

	@Test
	void templateTerkompilasiDanMenghasilkanPdf() throws IOException {
		byte[] pdf = new SertifikatPdfRenderer().render(contoh());

		assertThat(new String(pdf, 0, 5, StandardCharsets.ISO_8859_1)).isEqualTo("%PDF-");
		String mentah = new String(pdf, StandardCharsets.ISO_8859_1);
		assertThat(mentah).contains("DejaVuSans");          // font extension ter-embed, bukan font sistem
		assertThat(pdf.length).isBetween(5_000, 500_000);
		String keluar = System.getProperty("sertifikat.pdf.out");
		if (keluar != null) {
			Files.write(Path.of(keluar), pdf);
		}
	}

	@Test
	void parameterDiformatUntukTampilan() {
		Map<String, Object> p = SertifikatPdfRenderer.parameter(contoh());

		assertThat(p).containsEntry("NOMOR", "SK/JKT/202612/000001")
			.containsEntry("AKAD", "Kafalah bil Ujrah")
			.containsEntry("MAKFUL_LAHU", "Bank Syariah Nusantara (dummy)")
			.containsEntry("NOMOR_PKS", "PKS-001 (versi 1)")
			.containsEntry("NILAI_PENJAMINAN", "Rp 225.000.000")
			.containsEntry("COVERAGE", "75%")
			.containsEntry("IJK", "Rp 4.836.520 (LUNAS)")
			.containsEntry("JANGKA_WAKTU", "24 bulan")
			.containsEntry("PERIODE", "8 Desember 2026 s.d. 8 Desember 2028")
			.containsEntry("TANGGAL_TERBIT", "8 Desember 2026");
	}

	@Test
	void formatAngka() {
		assertThat(SertifikatPdfRenderer.rupiah(new BigDecimal("1234567.50"))).isEqualTo("Rp 1.234.568");
		assertThat(SertifikatPdfRenderer.persen(new BigDecimal("0.8250"))).isEqualTo("82,5%");
	}
}
