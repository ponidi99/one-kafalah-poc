package id.co.pgi.onekafalah.sertifikatijk.domain.ijk;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Test vector docs/01-POC-SPEC.md §5.2: plafond 300 jt, tenor 24, tarif 1,5%, coverage 75%, margin 10%. */
class IjkCalculatorTest {

	private final IjkCalculator calc = new IjkCalculator();

	private static IjkInput input(MetodeIjk metode, SkemaAngsuran skema, String margin) {
		return new IjkInput(new BigDecimal("300000000"), 24, margin == null ? null : new BigDecimal(margin),
				new BigDecimal("0.75"), metode, skema, new BigDecimal("0.015"), new BigDecimal("10000"),
				new BigDecimal("50000"));
	}

	private static IjkInput input(MetodeIjk metode, SkemaAngsuran skema) {
		return input(metode, skema, "0.10");
	}

	@ParameterizedTest
	@CsvSource({ "PLAFOND,FLAT,9000000", "OUTSTANDING,FLAT,4687500", "OUTSTANDING,EFEKTIF,4687500" })
	void testVectorEksak(MetodeIjk metode, SkemaAngsuran skema, long ijk) {
		IjkResult r = calc.hitung(input(metode, skema));
		assertThat(r.ijk()).isEqualByComparingTo(BigDecimal.valueOf(ijk));
		assertThat(r.nilaiPenjaminan()).isEqualByComparingTo("225000000");
		assertThat(r.serviceCharge()).isEqualByComparingTo(BigDecimal.valueOf(ijk + 60000));
	}

	@Test
	void testVectorAnuitas() {
		IjkResult r = calc.hitung(input(MetodeIjk.OUTSTANDING, SkemaAngsuran.ANUITAS));
		assertThat(r.ijk().longValueExact()).isCloseTo(4836520L, within(1L));
		assertThat(r.serviceCharge().longValueExact()).isCloseTo(4896520L, within(1L));
		assertThat(r.nilaiPenjaminan()).isEqualByComparingTo("225000000");
		assertThat(r.biayaMeterai()).isEqualByComparingTo("10000");
		assertThat(r.biayaAdministrasi()).isEqualByComparingTo("50000");
	}

	@Test
	void hasilAkhirDalamRupiahUtuh() {
		IjkResult r = calc.hitung(input(MetodeIjk.OUTSTANDING, SkemaAngsuran.ANUITAS));
		assertThat(r.ijk().scale()).isZero();
		assertThat(r.serviceCharge().scale()).isZero();
		assertThat(r.nilaiPenjaminan().scale()).isZero();
	}

	@Test
	void jadwalPerBulan() {
		for (SkemaAngsuran skema : SkemaAngsuran.values()) {
			IjkResult r = calc.hitung(input(MetodeIjk.OUTSTANDING, skema));
			assertThat(r.jadwal()).hasSize(24);
			assertThat(r.jadwal().get(0).bulan()).isEqualTo(1);
			assertThat(r.jadwal().get(0).outstandingAwal()).isEqualByComparingTo("300000000");
			assertThat(r.jadwal().get(0).ijkBulan()).isEqualByComparingTo("375000");
			assertThat(r.jadwal().get(23).bulan()).isEqualTo(24);
		}
	}

	@Test
	void jadwalFlatPokokLurus() {
		IjkResult r = calc.hitung(input(MetodeIjk.OUTSTANDING, SkemaAngsuran.FLAT));
		assertThat(r.jadwal().get(1).outstandingAwal()).isEqualByComparingTo("287500000");
		assertThat(r.jadwal().get(23).outstandingAwal()).isEqualByComparingTo("12500000");
		assertThat(r.jadwal().get(23).ijkBulan()).isEqualByComparingTo("15625");
	}

	@Test
	void jadwalAnuitasBulanTerakhirSamaDenganSatuAngsuranPokok() {
		IjkResult r = calc.hitung(input(MetodeIjk.OUTSTANDING, SkemaAngsuran.ANUITAS));
		BigDecimal r12 = new BigDecimal("0.10").divide(BigDecimal.valueOf(12), IjkCalculator.SCALE,
				java.math.RoundingMode.HALF_UP);
		BigDecimal angsuran = IjkCalculator.angsuranAnuitas(new BigDecimal("300000000"), r12, 24);
		// sisa pokok di awal bulan terakhir x memenuhi x·(1+r) = angsuran
		BigDecimal expected = angsuran.divide(BigDecimal.ONE.add(r12), 0, java.math.RoundingMode.HALF_UP);
		assertThat(r.jadwal().get(23).outstandingAwal().longValueExact()).isCloseTo(expected.longValueExact(),
				within(1L));
		assertThat(r.jadwal()).isSortedAccordingTo((a, b) -> b.outstandingAwal().compareTo(a.outstandingAwal()));
	}

	@Test
	void plafondJadwalTetap() {
		IjkResult r = calc.hitung(input(MetodeIjk.PLAFOND, null));
		assertThat(r.jadwal()).hasSize(24)
			.allSatisfy(j -> assertThat(j.outstandingAwal()).isEqualByComparingTo("300000000"));
	}

	@Test
	void anuitasMarginNolTidakError() {
		IjkResult r = calc.hitung(input(MetodeIjk.OUTSTANDING, SkemaAngsuran.ANUITAS, "0"));
		// margin 0 → pokok lurus, sama dengan FLAT
		assertThat(r.ijk()).isEqualByComparingTo("4687500");
	}

	@Test
	void inputTidakLengkapDitolak() {
		assertThatThrownBy(() -> calc.hitung(input(MetodeIjk.OUTSTANDING, null)))
			.isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> calc.hitung(input(MetodeIjk.OUTSTANDING, SkemaAngsuran.ANUITAS, null)))
			.isInstanceOf(IllegalArgumentException.class);
	}
}
