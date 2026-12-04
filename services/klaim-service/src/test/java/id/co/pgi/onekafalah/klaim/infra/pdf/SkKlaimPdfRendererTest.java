package id.co.pgi.onekafalah.klaim.infra.pdf;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Template JRXML 7 harus terkompilasi dan menghasilkan PDF dengan font DejaVu ter-embed (tanpa Spring/DB). */
class SkKlaimPdfRendererTest {

	static SkKlaimData contoh() {
		return new SkKlaimData("SKK/JKT/2026/00001", "KLM/JKT/2026/00001", "SK/JKT/202411/000101", "Rahmat Hidayat",
				"3273010808790008", "JKT", "EX_JPAS", 3, 95, LocalDate.of(2026, 12, 3), new BigDecimal("240000000.00"),
				new BigDecimal("0.7500"), new BigDecimal("300000000.00"), new BigDecimal("180000000.00"),
				new BigDecimal("180000000.00"), LocalDate.of(2026, 12, 8),
				List.of(new SkKlaimData.Persetujuan(1, "PEMRAKARSA_KLAIM", "SETUJU", "pemrakarsa.klaim"),
						new SkKlaimData.Persetujuan(2, "PEMUTUS_CABANG", "SETUJU", "pemutus.cabang")));
	}

	@Test
	void templateTerkompilasiDanMenghasilkanPdf() throws IOException {
		byte[] pdf = new SkKlaimPdfRenderer().render(contoh());

		assertThat(new String(pdf, 0, 5, StandardCharsets.ISO_8859_1)).isEqualTo("%PDF-");
		assertThat(new String(pdf, StandardCharsets.ISO_8859_1)).contains("DejaVuSans");
		assertThat(pdf.length).isBetween(5_000, 500_000);
		String keluar = System.getProperty("skklaim.pdf.out");
		if (keluar != null) {
			Files.write(Path.of(keluar), pdf);
		}
	}

	@Test
	void parameterDiformatUntukTampilan() {
		Map<String, Object> p = SkKlaimPdfRenderer.parameter(contoh());

		assertThat(p).containsEntry("NOMOR_SK", "SKK/JKT/2026/00001")
			.containsEntry("NILAI_DISETUJUI", "Rp 180.000.000")
			.containsEntry("OUTSTANDING", "Rp 240.000.000")
			.containsEntry("COVERAGE", "75%")
			.containsEntry("TANGGAL_WANPRESTASI", "3 Desember 2026")
			.containsEntry("TEMPAT_TANGGAL", "Cabang JKT, 8 Desember 2026")
			.containsEntry("PERSETUJUAN",
					"Level 1 – PEMRAKARSA_KLAIM: SETUJU oleh pemrakarsa.klaim\nLevel 2 – PEMUTUS_CABANG: SETUJU oleh pemutus.cabang");
	}
}
