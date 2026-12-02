package id.co.pgi.onekafalah.originasi.domain.matriks;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;

/** Aturan docs/01 §6.2: level yang dibutuhkan = semua baris aktif dengan {@code nilaiMin < nilai}, urut level. */
public final class MatriksKewenanganPolicy {

	public static final List<String> PROSES = List.of("PENJAMINAN", "KLAIM");

	private MatriksKewenanganPolicy() {
	}

	public static List<LevelKewenangan> levels(Collection<LevelKewenangan> barisAktif, BigDecimal nilai) {
		return barisAktif.stream()
			.filter(b -> b.nilaiMin().compareTo(nilai) < 0)
			.sorted(Comparator.comparingInt(LevelKewenangan::level))
			.toList();
	}
}
