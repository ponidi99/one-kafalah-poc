package id.co.pgi.onekafalah.originasi.infra.rules;

import static org.assertj.core.api.Assertions.assertThat;

import id.co.pgi.onekafalah.originasi.domain.permohonan.BlacklistHit;
import id.co.pgi.onekafalah.originasi.domain.permohonan.HasilRule;
import id.co.pgi.onekafalah.originasi.domain.permohonan.KeputusanRules;
import id.co.pgi.onekafalah.originasi.domain.permohonan.PermohonanFakta;
import id.co.pgi.onekafalah.originasi.domain.permohonan.SisaUcl;
import id.co.pgi.onekafalah.originasi.domain.pks.PksParams;
import id.co.pgi.onekafalah.originasi.domain.pks.PksParamsTest;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

/** Vektor uji A3 (docs/04): 300 jt → CAC; 1,2 M → CBC; tenor 72 → R03 gagal; NIK blacklist → R05 gagal. */
class PermohonanRulesEngineTest {

	static final PermohonanRulesEngine ENGINE = new PermohonanRulesEngine();
	static final LocalDate AKAD = LocalDate.of(2026, 12, 8);

	private final JsonMapper mapper = JsonMapper.builder().build();
	private final PksParams pks001 = PksParams.dariJson(mapper, PksParamsTest.PKS_001);
	private final SisaUcl uclPenuh = new SisaUcl(new BigDecimal("50000000000"));

	private static PermohonanFakta fakta(String plafond, int tenor, LocalDate akad) {
		BigDecimal p = new BigDecimal(plafond);
		return new PermohonanFakta("3273011505850001", p, tenor, p.multiply(new BigDecimal("0.75")), akad, true,
				LocalDate.of(2026, 1, 1), LocalDate.of(2027, 12, 31));
	}

	private static HasilRule rule(KeputusanRules k, String kode) {
		return k.getHasil().stream().filter(h -> h.kode().equals(kode)).findFirst().orElseThrow();
	}

	@Test
	void kasusA300JutaLulusSemuaDanCac() {
		KeputusanRules k = ENGINE.evaluasi(fakta("300000000", 24, AKAD), pks001, uclPenuh, null);

		assertThat(k.getHasil()).extracting(HasilRule::kode).containsExactly("R01", "R02", "R03", "R04", "R05", "R06");
		assertThat(k.lulusSemua()).isTrue();
		assertThat(k.getJenis()).isEqualTo("CAC");
		assertThat(rule(k, "R06").pesan()).isEqualTo("Plafond ≤ batas CAC Rp 500.000.000 → CAC");
	}

	@Test
	void kasusB1Koma2MiliarCbc() {
		KeputusanRules k = ENGINE.evaluasi(fakta("1200000000", 24, AKAD), pks001, uclPenuh, null);
		assertThat(k.lulusSemua()).isTrue();
		assertThat(k.getJenis()).isEqualTo("CBC");
	}

	@Test
	void tenor72GagalR03() {
		KeputusanRules k = ENGINE.evaluasi(fakta("300000000", 72, AKAD), pks001, uclPenuh, null);
		assertThat(rule(k, "R03").lulus()).isFalse();
		assertThat(rule(k, "R03").pesan()).contains("72", "60");
		assertThat(k.lulusSemua()).isFalse();
	}

	@Test
	void nikBlacklistGagalR05() {
		KeputusanRules k = ENGINE.evaluasi(fakta("300000000", 24, AKAD), pks001, uclPenuh,
				new BlacklistHit("3273010101800009", new BigDecimal("45000000")));
		assertThat(rule(k, "R05")).isEqualTo(new HasilRule("R05", false, "SHS belum lunas (saldo Rp 45.000.000)"));
		assertThat(k.getHasil()).filteredOn(h -> h.kode().equals("R05")).hasSize(1);
	}

	@Test
	void plafondDiLuarRentangUclKurangDanAkadDiLuarPksGagal() {
		KeputusanRules k = ENGINE.evaluasi(fakta("5000000", 24, LocalDate.of(2028, 1, 5)), pks001,
				new SisaUcl(BigDecimal.ZERO), null);
		assertThat(k.getHasil()).filteredOn(h -> !h.lulus()).extracting(HasilRule::kode)
			.containsExactly("R01", "R02", "R04");
	}

	@Test
	void ambangDariParamsBukanHardCode() {
		PksParams naik = mapper.treeToValue(
				PksParams.gabung(mapper, PksParamsTest.PKS_001, Map.of("batasPlafonCac", 1500000000L)), PksParams.class);
		assertThat(ENGINE.evaluasi(fakta("1200000000", 24, AKAD), naik, uclPenuh, null).getJenis()).isEqualTo("CAC");

		PksParams hanyaCac = mapper.treeToValue(
				PksParams.gabung(mapper, PksParamsTest.PKS_001, Map.of("jenisPengajuan", List.of("CAC"))),
				PksParams.class);
		KeputusanRules k = ENGINE.evaluasi(fakta("1200000000", 24, AKAD), hanyaCac, uclPenuh, null);
		assertThat(k.getJenis()).isNull();
		assertThat(rule(k, "R06").lulus()).isFalse();
	}

	@Test
	void r06SamaDenganJenisPreview() {
		for (String plafond : List.of("10000000", "500000000", "500000001", "1200000000")) {
			assertThat(ENGINE.evaluasi(fakta(plafond, 24, AKAD), pks001, uclPenuh, null).getJenis())
				.isEqualTo(pks001.jenisUntuk(new BigDecimal(plafond)));
		}
	}
}
