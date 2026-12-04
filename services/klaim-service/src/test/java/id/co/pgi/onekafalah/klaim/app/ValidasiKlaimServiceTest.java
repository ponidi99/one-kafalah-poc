package id.co.pgi.onekafalah.klaim.app;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import id.co.pgi.onekafalah.klaim.api.dto.KlaimRequest;
import id.co.pgi.onekafalah.klaim.domain.klaim.HasilRule;
import id.co.pgi.onekafalah.klaim.domain.klaim.KeputusanKlaim;
import id.co.pgi.onekafalah.klaim.domain.sertifikat.SertifikatRef;
import id.co.pgi.onekafalah.klaim.infra.persistence.SertifikatRefRepository;
import id.co.pgi.onekafalah.klaim.infra.rules.KlaimRulesEngine;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;

/** Rules klaim K01–K06 dengan Drools asli dan sertifikat seed SK/JKT/202411/000101 (V2__seed.sql). */
class ValidasiKlaimServiceTest {

	static final String NOMOR = "SK/JKT/202411/000101";
	static final String PARAMS_SEED = """
			{"minKolektibilitasKlaim": 3, "minHariTunggakanKlaim": 90, "daluwarsaKlaimHari": 180,
			 "formatNomorSkKlaim": "SKK/{CABANG}/{YYYY}/{SEQ5}"}""";

	static final KlaimRulesEngine ENGINE = new KlaimRulesEngine();

	private final SertifikatRefRepository repo = mock();
	private final Clock clock = Clock.fixed(Instant.parse("2026-12-03T03:00:00Z"), ZoneId.of("Asia/Jakarta"));
	private final ValidasiKlaimService service = new ValidasiKlaimService(repo, ENGINE, JsonMapper.builder().build(),
			clock);

	static SertifikatRef seed(String params) {
		return new SertifikatRef(NOMOR, "3273010808790008", "Rahmat Hidayat", "JKT", "EX_JPAS",
				new BigDecimal("300000000.00"), new BigDecimal("0.7500"), LocalDate.parse("2024-11-15"),
				LocalDate.parse("2027-11-15"), "LUNAS", params, OffsetDateTime.parse("2026-12-01T00:00:00+07:00"));
	}

	static KlaimRequest req(int kol, int hari, String wanprestasi, long nilai) {
		return new KlaimRequest(NOMOR, kol, hari, LocalDate.parse(wanprestasi), new BigDecimal("240000000"),
				BigDecimal.valueOf(nilai));
	}

	private KeputusanKlaim validasi(SertifikatRef s, KlaimRequest r) {
		when(repo.findById(NOMOR)).thenReturn(Optional.of(s));
		return service.validasi(r).keputusan();
	}

	private static Map<String, Boolean> hasil(KeputusanKlaim k) {
		return k.getChecklist().stream().collect(Collectors.toMap(HasilRule::kode, HasilRule::lulus));
	}

	@Test
	void kolektibilitas3Hari95Lulus() {
		KeputusanKlaim k = validasi(seed(PARAMS_SEED), req(3, 95, "2026-12-03", 180_000_000));

		assertThat(k.isLulus()).isTrue();
		assertThat(k.getChecklist()).extracting(HasilRule::kode).containsExactly("K01", "K02", "K03", "K04", "K05", "K06");
		assertThat(k.getNilaiDisetujui()).isEqualByComparingTo("180000000");
	}

	@Test
	void kolektibilitas2GagalK03() {
		KeputusanKlaim k = validasi(seed(PARAMS_SEED), req(2, 95, "2026-12-03", 180_000_000));

		assertThat(k.isLulus()).isFalse();
		assertThat(hasil(k)).containsEntry("K03", false).containsEntry("K01", true).containsEntry("K04", true)
			.containsEntry("K06", true);
		assertThat(k.getNilaiDisetujui()).isNull();
		assertThat(k.getChecklist().get(2).pesan()).isEqualTo("Kolektibilitas 2 < minimal 3");
	}

	@Test
	void ambangDariSnapshotPksBukanAngkaDiDrl() {
		String params = PARAMS_SEED.replace("\"minKolektibilitasKlaim\": 3", "\"minKolektibilitasKlaim\": 2");

		assertThat(hasil(validasi(seed(params), req(2, 95, "2026-12-03", 180_000_000)))).containsEntry("K03", true);
	}

	@Test
	void hariTunggakanKurangGagalK04() {
		assertThat(hasil(validasi(seed(PARAMS_SEED), req(3, 89, "2026-12-03", 180_000_000)))).containsEntry("K04", false);
	}

	@Test
	void daluwarsaK05() {
		// 2026-06-06 → 2026-12-03 = 180 hari (batas, lulus); 2026-06-05 = 181 hari (gagal)
		assertThat(hasil(validasi(seed(PARAMS_SEED), req(3, 95, "2026-06-06", 180_000_000)))).containsEntry("K05", true);
		assertThat(hasil(validasi(seed(PARAMS_SEED), req(3, 95, "2026-06-05", 180_000_000)))).containsEntry("K05", false);
		assertThat(hasil(validasi(seed(PARAMS_SEED), req(3, 95, "2026-12-04", 180_000_000)))).containsEntry("K05", false);
	}

	@Test
	void nilaiMelebihiBatasGagalK06() {
		// batas = min(240 jt × 0,75, 300 jt) = 180 jt
		KeputusanKlaim k = validasi(seed(PARAMS_SEED), req(3, 95, "2026-12-03", 180_000_001));

		assertThat(hasil(k)).containsEntry("K06", false);
		assertThat(k.getChecklist().get(5).pesan()).contains("Rp 180.000.000");
	}

	@Test
	void sertifikatSudahKlaimGagalK01() {
		SertifikatRef s = seed(PARAMS_SEED);
		s.tandaiKlaim(OffsetDateTime.now(clock));

		assertThat(hasil(validasi(s, req(3, 95, "2026-12-03", 180_000_000)))).containsEntry("K01", false);
	}

	@Test
	void sertifikatTidakAda404() {
		when(repo.findById(NOMOR)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> service.validasi(req(3, 95, "2026-12-03", 1)))
			.isInstanceOf(ResponseStatusException.class)
			.hasMessageContaining("404");
	}
}
