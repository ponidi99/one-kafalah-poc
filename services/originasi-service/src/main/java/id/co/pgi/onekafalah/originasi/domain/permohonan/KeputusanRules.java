package id.co.pgi.onekafalah.originasi.domain.permohonan;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Fakta keluaran Drools: daftar {@link HasilRule} dan keputusan jenis (R06). */
public class KeputusanRules {

	private final List<HasilRule> hasil = new ArrayList<>();
	private String jenis;

	public void tambah(String kode, boolean lulus, String pesan) {
		hasil.add(new HasilRule(kode, lulus, pesan));
	}

	public void setJenis(String jenis) {
		this.jenis = jenis;
	}

	public String getJenis() {
		return jenis;
	}

	/** Urut kode R01..R06. */
	public List<HasilRule> getHasil() {
		return hasil.stream().sorted(Comparator.comparing(HasilRule::kode)).toList();
	}

	public boolean lulusSemua() {
		return hasil.stream().allMatch(HasilRule::lulus);
	}
}
