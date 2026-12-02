package id.co.pgi.onekafalah.originasi.domain.pks;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.Map;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

public class PksParamsTest {

	/** Params PKS-001 dari V2__seed.sql. */
	public static final String PKS_001 = """
			{"jenisPengajuan": ["CAC","CBC"], "batasPlafonCac": 500000000, "coverage": 0.75,
			 "metodeIjk": "OUTSTANDING", "skemaAngsuran": "ANUITAS", "tarifIjkPerTahun": 0.015,
			 "minPlafond": 10000000, "maxPlafond": 5000000000, "maxTenorBulan": 60, "uclKuota": 50000000000,
			 "biayaMeterai": 10000, "biayaAdministrasi": 50000,
			 "minKolektibilitasKlaim": 3, "minHariTunggakanKlaim": 90, "daluwarsaKlaimHari": 180,
			 "formatNomorSertifikat": "SK/{CABANG}/{YYYY}{MM}/{SEQ6}", "formatNomorSkKlaim": "SKK/{CABANG}/{YYYY}/{SEQ5}"}
			""";

	private final JsonMapper mapper = JsonMapper.builder().build();

	@Test
	void seedTerbacaLengkap() {
		PksParams p = PksParams.dariJson(mapper, PKS_001);
		p.validasi();
		assertThat(p.metodeIjk()).isEqualTo(PksParams.MetodeIjk.OUTSTANDING);
		assertThat(p.batasPlafonCac()).isEqualByComparingTo("500000000");
		assertThat(p.jenisPengajuan()).containsExactly("CAC", "CBC");
	}

	@Test
	void perubahanSebagianDigabungDiAtasParamsAktif() {
		ObjectNode hasil = PksParams.gabung(mapper, PKS_001,
				Map.of("tarifIjkPerTahun", 0.0125, "batasPlafonCac", 1500000000L));

		PksParams p = mapper.treeToValue(hasil, PksParams.class);
		assertThat(p.tarifIjkPerTahun()).isEqualByComparingTo(new BigDecimal("0.0125"));
		assertThat(p.batasPlafonCac()).isEqualByComparingTo("1500000000");
		assertThat(p.coverage()).isEqualByComparingTo("0.75");
		assertThat(p.formatNomorSertifikat()).isEqualTo("SK/{CABANG}/{YYYY}{MM}/{SEQ6}");
	}

	@Test
	void kunciTakDikenalDitolak() {
		assertThatThrownBy(() -> PksParams.gabung(mapper, PKS_001, Map.of("tarifIjk", 0.01)))
			.isInstanceOf(PksParams.ParamsTidakValidException.class)
			.hasMessageContaining("tarifIjk");
	}

	@Test
	void enumTidakValidDitolak() {
		assertThatThrownBy(() -> PksParams.gabung(mapper, PKS_001, Map.of("metodeIjk", "BULANAN")))
			.isInstanceOf(PksParams.ParamsTidakValidException.class);
	}

	@Test
	void aturanKonsistensiDiperiksa() {
		assertThatThrownBy(() -> PksParams.gabung(mapper, PKS_001, Map.of("coverage", 1.5)))
			.isInstanceOf(PksParams.ParamsTidakValidException.class)
			.hasMessageContaining("coverage");
		assertThatThrownBy(() -> PksParams.gabung(mapper, PKS_001, Map.of("jenisPengajuan", java.util.List.of("XYZ"))))
			.hasMessageContaining("jenisPengajuan");
	}

	@Test
	void parameterWajibTidakBolehHilang() {
		assertThatThrownBy(() -> PksParams.gabung(mapper, "{\"coverage\": 0.5}", Map.of("tarifIjkPerTahun", 0.01)))
			.isInstanceOf(PksParams.ParamsTidakValidException.class)
			.hasMessageContaining("Parameter wajib diisi");
	}

	@Test
	void jenisPengajuanMengikutiBatasPlafonCac() {
		PksParams p = PksParams.dariJson(mapper, PKS_001);
		assertThat(p.jenisUntuk(new BigDecimal("300000000"))).isEqualTo("CAC");
		assertThat(p.jenisUntuk(new BigDecimal("500000000"))).isEqualTo("CAC");
		assertThat(p.jenisUntuk(new BigDecimal("1200000000"))).isEqualTo("CBC");
		PksParams hanyaCac = mapper.treeToValue(PksParams.gabung(mapper, PKS_001, Map.of("jenisPengajuan", java.util.List.of("CAC"))), PksParams.class);
		assertThat(hanyaCac.jenisUntuk(new BigDecimal("1200000000"))).isNull();
	}
}
