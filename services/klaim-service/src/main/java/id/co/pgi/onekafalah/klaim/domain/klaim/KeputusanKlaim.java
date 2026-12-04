package id.co.pgi.onekafalah.klaim.domain.klaim;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Fakta keluaran klaim.drl: checklist K01–K06 (urut kode) dan nilai disetujui. */
public class KeputusanKlaim {

	private final List<HasilRule> checklist = new ArrayList<>();
	private BigDecimal nilaiDisetujui;

	public void tambah(String kode, boolean lulus, String pesan) {
		checklist.add(new HasilRule(kode, lulus, pesan));
	}

	public void setNilaiDisetujui(BigDecimal nilaiDisetujui) {
		this.nilaiDisetujui = nilaiDisetujui;
	}

	public List<HasilRule> getChecklist() {
		return checklist.stream().sorted(Comparator.comparing(HasilRule::kode)).toList();
	}

	public boolean isLulus() {
		return !checklist.isEmpty() && checklist.stream().allMatch(HasilRule::lulus);
	}

	/** Nilai disetujui hanya bila semua rule lulus; selain itu null. */
	public BigDecimal getNilaiDisetujui() {
		return isLulus() ? nilaiDisetujui : null;
	}
}
