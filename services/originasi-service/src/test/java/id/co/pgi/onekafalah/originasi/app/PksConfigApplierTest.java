package id.co.pgi.onekafalah.originasi.app;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import id.co.pgi.onekafalah.originasi.domain.konfigurasi.KonfigurasiDraft;
import id.co.pgi.onekafalah.originasi.domain.konfigurasi.TipeKonfigurasi;
import id.co.pgi.onekafalah.originasi.domain.pks.Mitra;
import id.co.pgi.onekafalah.originasi.domain.pks.Pks;
import id.co.pgi.onekafalah.originasi.domain.pks.PksParamsTest;
import id.co.pgi.onekafalah.originasi.domain.pks.PksVersi;
import id.co.pgi.onekafalah.originasi.domain.pks.Produk;
import id.co.pgi.onekafalah.originasi.domain.pks.StatusVersi;
import id.co.pgi.onekafalah.originasi.infra.persistence.AuditTrailRepository;
import id.co.pgi.onekafalah.originasi.infra.persistence.KonfigurasiDraftRepository;
import id.co.pgi.onekafalah.originasi.infra.persistence.PksRepository;
import id.co.pgi.onekafalah.originasi.infra.persistence.PksVersiRepository;
import id.co.pgi.onekafalah.originasi.infra.security.CurrentUser;
import id.co.pgi.onekafalah.originasi.infra.security.UserContext;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Draft PKS (gabung params) dan penerapannya saat approve. */
class PksConfigApplierTest {

	private final JsonMapper mapper = JsonMapper.builder().build();
	private final PksRepository pksRepository = mock();
	private final PksVersiRepository versiRepository = mock();
	private final KonfigurasiDraftRepository draftRepository = mock();
	private final AuditTrailRepository auditRepository = mock();
	private PksService pksService;
	private PksConfigApplier applier;

	@BeforeEach
	void setUp() {
		pksService = new PksService(pksRepository, versiRepository, draftRepository,
				new AuditService(auditRepository, KonfigurasiServiceTest.CLOCK), mapper, KonfigurasiServiceTest.CLOCK);
		applier = new PksConfigApplier(versiRepository, pksService, mapper);
		Pks pks = new Pks(1L, "PKS-001", new Mitra(1L, "BSN", "Bank Syariah Nusantara (dummy)", "BANK_SYARIAH"),
				new Produk(1L, "PMK-SY", "Pembiayaan Modal Kerja Syariah", "CF"), LocalDate.parse("2026-01-01"),
				LocalDate.parse("2027-12-31"));
		when(pksRepository.findWithMitraProduk(1L)).thenReturn(Optional.of(pks));
		PksVersi v1 = PksVersi.aktifBaru(1L, 1, PksParamsTest.PKS_001, LocalDate.parse("2026-01-01"), "seed", "seed",
				OffsetDateTime.now(KonfigurasiServiceTest.CLOCK), "awal");
		when(versiRepository.findByPksIdAndStatus(1L, StatusVersi.AKTIF)).thenReturn(Optional.of(v1));
		when(versiRepository.maxVersi(1L)).thenReturn(1);
		when(versiRepository.save(any())).thenAnswer(i -> i.getArgument(0));
		when(draftRepository.save(any())).thenAnswer(i -> i.getArgument(0));
		when(auditRepository.save(any())).thenAnswer(i -> i.getArgument(0));
		UserContext.set(new CurrentUser("admin.konfig", Set.of("ADMIN_KONFIGURASI")));
	}

	@AfterEach
	void clear() {
		UserContext.clear();
	}

	@Test
	void draftMenyimpanParamsLengkapDanSnapshotSebelum() {
		DraftView draft = pksService.buatDraft(1L, Map.of("tarifIjkPerTahun", 0.0125), LocalDate.parse("2026-12-08"),
				"Tarif turun");

		assertThat(draft.tipe()).isEqualTo(TipeKonfigurasi.PKS);
		assertThat(draft.referensi()).isEqualTo("1");
		assertThat(draft.dibuatOleh()).isEqualTo("admin.konfig");
		assertThat(draft.payload().get("params").get("tarifIjkPerTahun").decimalValue()).isEqualByComparingTo("0.0125");
		assertThat(draft.payload().get("params").get("coverage").decimalValue()).isEqualByComparingTo("0.75");
		assertThat(draft.payload().get("berlakuMulai").asString()).isEqualTo("2026-12-08");
		assertThat(draft.sebelum().get("versi").asInt()).isEqualTo(1);
		assertThat(draft.sebelum().get("params").get("tarifIjkPerTahun").decimalValue()).isEqualByComparingTo("0.015");
	}

	@Test
	void draftParamsTidakValidMenjadi400() {
		assertThatThrownBy(() -> pksService.buatDraft(1L, Map.of("coverage", 2), LocalDate.parse("2026-12-08"), null))
			.isInstanceOf(ResponseStatusException.class)
			.hasMessageContaining("400");
	}

	@Test
	void draftOlehBukanAdminKonfigurasiDitolak() {
		UserContext.set(new CurrentUser("approver.konfig", Set.of("APPROVER_KONFIGURASI")));
		assertThatThrownBy(() -> pksService.buatDraft(1L, Map.of("coverage", 0.8), LocalDate.parse("2026-12-08"), null))
			.hasMessageContaining("403");
	}

	@Test
	void approveMenonaktifkanVersiLamaSebelumMenyimpanVersiBaru() {
		DraftView view = pksService.buatDraft(1L, Map.of("batasPlafonCac", 1500000000L), LocalDate.parse("2026-12-08"),
				"Batas CAC naik");
		KonfigurasiDraft draft = KonfigurasiDraft.baru(TipeKonfigurasi.PKS, "1", mapper.writeValueAsString(view.payload()),
				null, "admin.konfig", "Batas CAC naik", OffsetDateTime.now(KonfigurasiServiceTest.CLOCK));

		ConfigApplier.Hasil hasil = applier.terapkan(draft, "approver.konfig",
				OffsetDateTime.now(KonfigurasiServiceTest.CLOCK));

		InOrder urutan = inOrder(versiRepository);
		urutan.verify(versiRepository).nonaktifkan(1L);
		ArgumentCaptor<PksVersi> baru = ArgumentCaptor.forClass(PksVersi.class);
		urutan.verify(versiRepository).save(baru.capture());
		assertThat(baru.getValue().getVersi()).isEqualTo(2);
		assertThat(baru.getValue().getStatus()).isEqualTo(StatusVersi.AKTIF);
		assertThat(baru.getValue().getDibuatOleh()).isEqualTo("admin.konfig");
		assertThat(baru.getValue().getDisetujuiOleh()).isEqualTo("approver.konfig");
		assertThat(baru.getValue().getBerlakuMulai()).isEqualTo(LocalDate.parse("2026-12-08"));
		assertThat(mapper.readTree(baru.getValue().getParams()).get("batasPlafonCac").asLong()).isEqualTo(1500000000L);

		assertThat(hasil.kode()).isEqualTo("1");
		assertThat(hasil.versi()).isEqualTo(2);
		JsonNode sebelum = mapper.readTree(hasil.sebelumJson());
		JsonNode sesudah = mapper.readTree(hasil.sesudahJson());
		assertThat(sebelum.get("versi").asInt()).isEqualTo(1);
		assertThat(sebelum.get("params").get("batasPlafonCac").asLong()).isEqualTo(500000000L);
		assertThat(sesudah.get("versi").asInt()).isEqualTo(2);
		assertThat(sesudah.get("params").get("batasPlafonCac").asLong()).isEqualTo(1500000000L);
	}
}
