package id.co.pgi.onekafalah.klaim.domain.klaim;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class FormatNomorTest {

	private static final LocalDate TGL = LocalDate.of(2026, 12, 8);

	@Test
	void formatSeedPksSesuaiNaskahDemo() {
		FormatNomor f = FormatNomor.resolve("SK/{CABANG}/{YYYY}{MM}/{SEQ6}", "JKT", TGL);
		assertThat(f.prefix()).isEqualTo("SK/JKT/202612/{SEQ6}");
		assertThat(f.nomor(1)).isEqualTo("SK/JKT/202612/000001");
		assertThat(f.nomor(123456)).isEqualTo("SK/JKT/202612/123456");
	}

	@Test
	void prefixBerbedaPerCabangDanBulan() {
		assertThat(FormatNomor.resolve("SK/{CABANG}/{YYYY}{MM}/{SEQ6}", "BDG", TGL).prefix())
			.isEqualTo("SK/BDG/202612/{SEQ6}");
		assertThat(FormatNomor.resolve("SK/{CABANG}/{YYYY}{MM}/{SEQ6}", "JKT", LocalDate.of(2027, 1, 2)).nomor(7))
			.isEqualTo("SK/JKT/202701/000007");
	}

	@Test
	void formatLainDariKonfigurasiPks() {
		assertThat(FormatNomor.resolve("KFL-{YYYY}-{CABANG}-{SEQ4}", "SBY", TGL).nomor(42)).isEqualTo("KFL-2026-SBY-0042");
	}

	@Test
	void formatTidakValidDitolak() {
		assertThatThrownBy(() -> FormatNomor.resolve("SK/{CABANG}", "JKT", TGL)).hasMessageContaining("{SEQn}");
		assertThatThrownBy(() -> FormatNomor.resolve("{SEQ2}/{SEQ3}", "JKT", TGL)).hasMessageContaining("tepat satu");
		assertThatThrownBy(() -> FormatNomor.resolve("SK/{KOTA}/{SEQ6}", "JKT", TGL)).hasMessageContaining("tak dikenal");
		assertThatThrownBy(() -> FormatNomor.resolve(" ", "JKT", TGL)).hasMessageContaining("kosong");
	}

	@Test
	void urutMelebihiDigitDitolak() {
		assertThatThrownBy(() -> FormatNomor.resolve("X/{SEQ2}", "JKT", TGL).nomor(100))
			.isInstanceOf(IllegalStateException.class);
	}

	@Test
	void formatSkKlaimDanNomorKlaim() {
		FormatNomor sk = FormatNomor.resolve("SKK/{CABANG}/{YYYY}/{SEQ5}", "JKT", TGL);
		assertThat(sk.prefix()).isEqualTo("SKK/JKT/2026/{SEQ5}");
		assertThat(sk.nomor(1)).isEqualTo("SKK/JKT/2026/00001");
		assertThat(FormatNomor.resolve("KLM/{CABANG}/{YYYY}/{SEQ5}", "JKT", TGL).nomor(12)).isEqualTo("KLM/JKT/2026/00012");
	}
}
