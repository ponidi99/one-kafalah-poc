package id.co.pgi.onekafalah.originasi.domain.pks;

import java.lang.reflect.RecordComponent;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * Parameter PKS (docs/01 §5.1), isi JSONB {@code pks_versi.params}. Tidak ada ambang yang di-hard-code: semua aturan
 * membaca nilai dari sini.
 */
public record PksParams(
		List<String> jenisPengajuan,
		BigDecimal batasPlafonCac,
		BigDecimal coverage,
		MetodeIjk metodeIjk,
		SkemaAngsuran skemaAngsuran,
		BigDecimal tarifIjkPerTahun,
		BigDecimal minPlafond,
		BigDecimal maxPlafond,
		Integer maxTenorBulan,
		BigDecimal uclKuota,
		BigDecimal biayaMeterai,
		BigDecimal biayaAdministrasi,
		Integer minKolektibilitasKlaim,
		Integer minHariTunggakanKlaim,
		Integer daluwarsaKlaimHari,
		String formatNomorSertifikat,
		String formatNomorSkKlaim) {

	public enum MetodeIjk {
		PLAFOND, OUTSTANDING
	}

	public enum SkemaAngsuran {
		FLAT, EFEKTIF, ANUITAS
	}

	public static final Set<String> JENIS_VALID = Set.of("CAC", "CBC");

	public static final Set<String> KUNCI = Arrays.stream(PksParams.class.getRecordComponents())
		.map(RecordComponent::getName)
		.collect(Collectors.toUnmodifiableSet());

	/** Parameter tidak valid (draft ditolak dengan 400). */
	public static class ParamsTidakValidException extends RuntimeException {

		private final List<String> kesalahan;

		public ParamsTidakValidException(List<String> kesalahan) {
			super(String.join("; ", kesalahan));
			this.kesalahan = List.copyOf(kesalahan);
		}

		public List<String> kesalahan() {
			return kesalahan;
		}
	}

	public static PksParams dariJson(JsonMapper mapper, String json) {
		return mapper.readValue(json, PksParams.class);
	}

	/**
	 * Menggabungkan perubahan (boleh sebagian) di atas params aktif, lalu memvalidasi hasilnya.
	 * @return JSON params lengkap hasil gabungan
	 * @throws ParamsTidakValidException bila ada kunci tak dikenal, tipe salah, atau aturan dilanggar
	 */
	public static ObjectNode gabung(JsonMapper mapper, String paramsAktifJson, Map<String, Object> perubahan) {
		List<String> kesalahan = new ArrayList<>();
		perubahan.keySet().stream()
			.filter(k -> !KUNCI.contains(k))
			.sorted()
			.forEach(k -> kesalahan.add("Kunci parameter tidak dikenal: " + k));
		if (!kesalahan.isEmpty()) {
			throw new ParamsTidakValidException(kesalahan);
		}
		ObjectNode hasil = paramsAktifJson == null ? mapper.createObjectNode()
				: (ObjectNode) mapper.readTree(paramsAktifJson);
		JsonNode delta = mapper.valueToTree(perubahan);
		delta.properties().forEach(e -> hasil.set(e.getKey(), e.getValue()));

		PksParams params;
		try {
			params = mapper.treeToValue(hasil, PksParams.class);
		}
		catch (JacksonException ex) {
			throw new ParamsTidakValidException(List.of("Format parameter tidak valid: " + ex.getOriginalMessage()));
		}
		params.validasi();
		return hasil;
	}

	/**
	 * Jenis pengajuan untuk plafond ini: CAC bila PKS mengizinkan CAC dan plafond ≤ batasPlafonCac, selain itu CBC bila
	 * diizinkan; {@code null} bila tidak ada jenis yang cocok (permohonan akan ditolak rule R06).
	 */
	public String jenisUntuk(BigDecimal plafond) {
		if (jenisPengajuan.contains("CAC") && plafond.compareTo(batasPlafonCac) <= 0) {
			return "CAC";
		}
		return jenisPengajuan.contains("CBC") ? "CBC" : null;
	}

	/** Aturan kelengkapan dan konsistensi parameter. */
	public void validasi() {
		List<String> kesalahan = new ArrayList<>();
		for (RecordComponent c : PksParams.class.getRecordComponents()) {
			try {
				if (c.getAccessor().invoke(this) == null) {
					kesalahan.add("Parameter wajib diisi: " + c.getName());
				}
			}
			catch (ReflectiveOperationException ex) {
				throw new IllegalStateException(ex);
			}
		}
		if (!kesalahan.isEmpty()) {
			throw new ParamsTidakValidException(kesalahan);
		}
		if (jenisPengajuan.isEmpty() || !JENIS_VALID.containsAll(jenisPengajuan)) {
			kesalahan.add("jenisPengajuan harus berisi CAC dan/atau CBC");
		}
		if (coverage.signum() <= 0 || coverage.compareTo(BigDecimal.ONE) > 0) {
			kesalahan.add("coverage harus > 0 dan ≤ 1");
		}
		if (tarifIjkPerTahun.signum() <= 0 || tarifIjkPerTahun.compareTo(BigDecimal.ONE) >= 0) {
			kesalahan.add("tarifIjkPerTahun harus > 0 dan < 1");
		}
		if (minPlafond.signum() < 0 || minPlafond.compareTo(maxPlafond) > 0) {
			kesalahan.add("minPlafond harus ≥ 0 dan ≤ maxPlafond");
		}
		if (batasPlafonCac.signum() < 0 || uclKuota.signum() < 0 || biayaMeterai.signum() < 0
				|| biayaAdministrasi.signum() < 0) {
			kesalahan.add("batasPlafonCac, uclKuota, biayaMeterai, biayaAdministrasi tidak boleh negatif");
		}
		if (maxTenorBulan <= 0 || minKolektibilitasKlaim <= 0 || minHariTunggakanKlaim < 0 || daluwarsaKlaimHari <= 0) {
			kesalahan.add("maxTenorBulan, minKolektibilitasKlaim, daluwarsaKlaimHari harus > 0; minHariTunggakanKlaim ≥ 0");
		}
		if (formatNomorSertifikat.isBlank() || formatNomorSkKlaim.isBlank()) {
			kesalahan.add("Format nomor tidak boleh kosong");
		}
		if (!kesalahan.isEmpty()) {
			throw new ParamsTidakValidException(kesalahan);
		}
	}
}
