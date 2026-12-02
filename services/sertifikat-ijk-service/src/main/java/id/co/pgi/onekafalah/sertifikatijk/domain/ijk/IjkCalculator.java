package id.co.pgi.onekafalah.sertifikatijk.domain.ijk;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * Engine IJK stateless, Java murni (tanpa Spring). Rumus: docs/01-POC-SPEC.md §5.2.
 * <p>
 * Semua nilai antara dihitung dengan BigDecimal skala 10 (HALF_UP). Pembulatan ke rupiah (HALF_UP) hanya pada hasil
 * akhir: {@code nilaiPenjaminan}, {@code ijk}, biaya, dan {@code serviceCharge}. Total {@code ijk} dijumlahkan dari
 * nilai per bulan yang <em>belum</em> dibulatkan; baris jadwal dibulatkan ke rupiah hanya untuk tampilan, sehingga
 * jumlah baris jadwal bisa berbeda beberapa rupiah dari {@code ijk}.
 */
public final class IjkCalculator {

	static final int SCALE = 10;

	private static final RoundingMode RM = RoundingMode.HALF_UP;

	private static final BigDecimal DUA_BELAS = BigDecimal.valueOf(12);

	public IjkResult hitung(IjkInput in) {
		int n = in.tenorBulan();
		if (n < 1) {
			throw new IllegalArgumentException("tenorBulan minimal 1");
		}
		BigDecimal plafond = s(in.plafond());
		BigDecimal tarifBulanan = in.tarifIjkPerTahun().divide(DUA_BELAS, SCALE, RM);
		List<BigDecimal> outstanding = outstandingAwal(in, plafond, n);

		BigDecimal ijk = BigDecimal.ZERO;
		List<IjkResult.JadwalBulan> jadwal = new ArrayList<>(n);
		for (int m = 1; m <= n; m++) {
			BigDecimal out = outstanding.get(m - 1);
			BigDecimal ijkBulan = s(out.multiply(tarifBulanan));
			ijk = ijk.add(ijkBulan);
			jadwal.add(new IjkResult.JadwalBulan(m, rupiah(out), rupiah(ijkBulan)));
		}

		BigDecimal meterai = in.biayaMeterai();
		BigDecimal admin = in.biayaAdministrasi();
		BigDecimal serviceCharge = ijk.add(meterai).add(admin);
		return new IjkResult(rupiah(plafond.multiply(in.coverage())), rupiah(ijk), rupiah(meterai), rupiah(admin),
				rupiah(serviceCharge), List.copyOf(jadwal));
	}

	private static List<BigDecimal> outstandingAwal(IjkInput in, BigDecimal plafond, int n) {
		List<BigDecimal> result = new ArrayList<>(n);
		if (in.metodeIjk() == MetodeIjk.PLAFOND) {
			for (int m = 1; m <= n; m++) {
				result.add(plafond);
			}
			return result;
		}
		SkemaAngsuran skema = in.skemaAngsuran();
		if (skema == null) {
			throw new IllegalArgumentException("skemaAngsuran wajib untuk metode OUTSTANDING");
		}
		switch (skema) {
			case FLAT, EFEKTIF -> {
				// pokok lurus: outstandingAwal_m = plafond × (1 − (m−1)/n)
				BigDecimal bn = BigDecimal.valueOf(n);
				for (int m = 1; m <= n; m++) {
					BigDecimal porsi = BigDecimal.ONE.subtract(BigDecimal.valueOf(m - 1).divide(bn, SCALE, RM));
					result.add(s(plafond.multiply(porsi)));
				}
			}
			case ANUITAS -> {
				BigDecimal margin = in.marginPerTahun();
				if (margin == null) {
					throw new IllegalArgumentException("marginPerTahun wajib untuk skema ANUITAS");
				}
				BigDecimal r = margin.divide(DUA_BELAS, SCALE, RM);
				BigDecimal angsuran = angsuranAnuitas(plafond, r, n);
				BigDecimal out = plafond;
				for (int m = 1; m <= n; m++) {
					result.add(out);
					BigDecimal pokok = angsuran.subtract(s(out.multiply(r)));
					out = out.subtract(pokok);
				}
			}
		}
		return result;
	}

	/** {@code angsuran = P·r / (1 − (1+r)^−n)}; untuk r = 0 → P/n. */
	static BigDecimal angsuranAnuitas(BigDecimal plafond, BigDecimal r, int n) {
		if (r.signum() == 0) {
			return plafond.divide(BigDecimal.valueOf(n), SCALE, RM);
		}
		BigDecimal diskonto = BigDecimal.ONE.divide(BigDecimal.ONE.add(r).pow(n), SCALE, RM);
		return s(plafond.multiply(r)).divide(BigDecimal.ONE.subtract(diskonto), SCALE, RM);
	}

	private static BigDecimal s(BigDecimal v) {
		return v.setScale(SCALE, RM);
	}

	private static BigDecimal rupiah(BigDecimal v) {
		return v.setScale(0, RM);
	}
}
