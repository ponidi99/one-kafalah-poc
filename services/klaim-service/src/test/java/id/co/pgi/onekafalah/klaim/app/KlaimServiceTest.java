package id.co.pgi.onekafalah.klaim.app;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import id.co.pgi.onekafalah.klaim.api.dto.KlaimView;
import id.co.pgi.onekafalah.klaim.domain.klaim.Klaim;
import id.co.pgi.onekafalah.klaim.domain.klaim.StatusKlaim;
import id.co.pgi.onekafalah.klaim.infra.matriks.LevelKewenangan;
import id.co.pgi.onekafalah.klaim.infra.matriks.MatriksClient;
import id.co.pgi.onekafalah.klaim.infra.pdf.SkKlaimPdfRenderer;
import id.co.pgi.onekafalah.klaim.infra.persistence.KlaimRepository;
import id.co.pgi.onekafalah.klaim.infra.persistence.NomorUrutRepository;
import id.co.pgi.onekafalah.klaim.infra.persistence.PersetujuanKlaimRepository;
import id.co.pgi.onekafalah.klaim.infra.persistence.SertifikatRefRepository;
import id.co.pgi.onekafalah.klaim.infra.security.CurrentUser;
import id.co.pgi.onekafalah.klaim.infra.security.UserContext;
import id.co.pgi.onekafalah.klaim.infra.workflow.PersetujuanKlaimWorkflow;
import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;

class KlaimServiceTest {

	static final List<LevelKewenangan> DUA_LEVEL = List.of(
			new LevelKewenangan(1, "PEMRAKARSA_KLAIM", BigDecimal.ZERO),
			new LevelKewenangan(2, "PEMUTUS_CABANG", BigDecimal.ZERO));

	private final SertifikatRefRepository sertifikatRepo = mock();
	private final KlaimRepository klaimRepo = mock();
	private final NomorUrutRepository nomorUrut = mock();
	private final MatriksClient matriks = mock();
	private final PersetujuanKlaimWorkflow workflow = mock();
	private final AuditService audit = mock();
	private final Clock clock = Clock.fixed(Instant.parse("2026-12-03T03:00:00Z"), ZoneId.of("Asia/Jakarta"));
	private final JsonMapper mapper = JsonMapper.builder().build();
	private final KlaimService service = new KlaimService(
			new ValidasiKlaimService(sertifikatRepo, ValidasiKlaimServiceTest.ENGINE, mapper, clock), klaimRepo,
			mock(PersetujuanKlaimRepository.class), sertifikatRepo, nomorUrut, matriks, workflow, audit,
			mock(SkKlaimPdfRenderer.class), mapper, clock, "KLM/{CABANG}/{YYYY}/{SEQ5}");

	@BeforeEach
	void setUp() {
		UserContext.set(new CurrentUser("maker.jkt", Set.of("MAKER_CABANG")));
		when(sertifikatRepo.findById(ValidasiKlaimServiceTest.NOMOR))
			.thenReturn(Optional.of(ValidasiKlaimServiceTest.seed(ValidasiKlaimServiceTest.PARAMS_SEED)));
		when(nomorUrut.berikutnya("KLM/JKT/2026/{SEQ5}")).thenReturn(1L);
		when(klaimRepo.save(any())).thenAnswer(inv -> {
			Klaim k = inv.getArgument(0);
			Field id = Klaim.class.getDeclaredField("id");
			id.setAccessible(true);
			id.set(k, 7L);
			return k;
		});
		when(workflow.mulai(any(), anyString(), any(), any())).thenReturn("pi-1");
	}

	@AfterEach
	void tearDown() {
		UserContext.clear();
	}

	@Test
	void lulusMulaiPersetujuanDenganLevelMatriks() {
		when(matriks.levels(any())).thenReturn(DUA_LEVEL);

		KlaimView v = service.ajukan(ValidasiKlaimServiceTest.req(3, 95, "2026-12-03", 180_000_000));

		assertThat(v.nomor()).isEqualTo("KLM/JKT/2026/00001");
		assertThat(v.status()).isEqualTo(StatusKlaim.MENUNGGU_PERSETUJUAN);
		assertThat(v.nilaiDisetujui()).isEqualByComparingTo("180000000");
		assertThat(v.checklist()).hasSize(6);
		assertThat(v.dibuatOleh()).isEqualTo("maker.jkt");
		ArgumentCaptor<BigDecimal> nilai = ArgumentCaptor.forClass(BigDecimal.class);
		verify(matriks).levels(nilai.capture());
		assertThat(nilai.getValue()).isEqualByComparingTo("180000000");
		verify(workflow).mulai(eq(7L), eq("KLM/JKT/2026/00001"), any(), eq(DUA_LEVEL));
		verify(audit).catat(eq("KLAIM"), eq("7"), eq("AJUKAN"), any(), any());
	}

	@Test
	void gagalValidasiDitolakSistemTanpaProses() {
		KlaimView v = service.ajukan(ValidasiKlaimServiceTest.req(2, 95, "2026-12-03", 180_000_000));

		assertThat(v.status()).isEqualTo(StatusKlaim.DITOLAK_SISTEM);
		assertThat(v.nilaiDisetujui()).isNull();
		verify(matriks, never()).levels(any());
		verify(workflow, never()).mulai(any(), any(), any(), any());
	}

	@Test
	void matriksTidakTerbaca503TanpaSimpan() {
		when(matriks.levels(any())).thenThrow(new IllegalStateException("timeout"));

		assertThatThrownBy(() -> service.ajukan(ValidasiKlaimServiceTest.req(3, 95, "2026-12-03", 180_000_000)))
			.isInstanceOf(ResponseStatusException.class)
			.hasMessageContaining("503");
		verify(klaimRepo, never()).save(any());
	}

	@Test
	void klaimMenungguUntukSertifikatSama409() {
		when(klaimRepo.existsByNomorSertifikatAndStatus(ValidasiKlaimServiceTest.NOMOR,
				StatusKlaim.MENUNGGU_PERSETUJUAN)).thenReturn(true);

		assertThatThrownBy(() -> service.ajukan(ValidasiKlaimServiceTest.req(3, 95, "2026-12-03", 180_000_000)))
			.isInstanceOf(ResponseStatusException.class)
			.hasMessageContaining("409");
	}

	@Test
	void tanpaUser401() {
		UserContext.clear();

		assertThatThrownBy(() -> service.ajukan(ValidasiKlaimServiceTest.req(3, 95, "2026-12-03", 180_000_000)))
			.hasMessageContaining("401");
	}
}
