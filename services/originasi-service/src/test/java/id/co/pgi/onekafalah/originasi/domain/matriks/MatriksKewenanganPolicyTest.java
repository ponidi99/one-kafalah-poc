package id.co.pgi.onekafalah.originasi.domain.matriks;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

/** docs/01 §6.2 dengan baris seed V2__seed.sql. */
class MatriksKewenanganPolicyTest {

	static final List<LevelKewenangan> PENJAMINAN = List.of(
			new LevelKewenangan(4, "DIREKSI", new BigDecimal("2500000000")),
			new LevelKewenangan(1, "CHECKER_CABANG", BigDecimal.ZERO),
			new LevelKewenangan(3, "KEPALA_WILAYAH", new BigDecimal("750000000")),
			new LevelKewenangan(2, "KEPALA_CABANG", BigDecimal.ZERO));

	static final List<LevelKewenangan> KLAIM = List.of(
			new LevelKewenangan(1, "PEMRAKARSA_KLAIM", BigDecimal.ZERO),
			new LevelKewenangan(2, "PEMUTUS_CABANG", BigDecimal.ZERO),
			new LevelKewenangan(3, "PEMUTUS_WILAYAH", new BigDecimal("250000000")));

	private static List<String> jabatan(List<LevelKewenangan> rows, String nilai) {
		return MatriksKewenanganPolicy.levels(rows, new BigDecimal(nilai)).stream().map(LevelKewenangan::jabatan).toList();
	}

	@Test
	void penjaminan225jtButuhCheckerDanKepalaCabang() {
		assertThat(jabatan(PENJAMINAN, "225000000")).containsExactly("CHECKER_CABANG", "KEPALA_CABANG");
	}

	@Test
	void penjaminan900jtMenambahKepalaWilayah() {
		assertThat(jabatan(PENJAMINAN, "900000000")).containsExactly("CHECKER_CABANG", "KEPALA_CABANG",
				"KEPALA_WILAYAH");
	}

	@Test
	void penjaminan3MMenambahDireksi() {
		assertThat(jabatan(PENJAMINAN, "3000000000")).containsExactly("CHECKER_CABANG", "KEPALA_CABANG",
				"KEPALA_WILAYAH", "DIREKSI");
	}

	@Test
	void ambangBersifatLebihDariBukanSamaDengan() {
		assertThat(jabatan(PENJAMINAN, "750000000.00")).containsExactly("CHECKER_CABANG", "KEPALA_CABANG");
	}

	@Test
	void klaim300jtButuhTigaLevel() {
		assertThat(jabatan(KLAIM, "300000000")).containsExactly("PEMRAKARSA_KLAIM", "PEMUTUS_CABANG",
				"PEMUTUS_WILAYAH");
	}
}
