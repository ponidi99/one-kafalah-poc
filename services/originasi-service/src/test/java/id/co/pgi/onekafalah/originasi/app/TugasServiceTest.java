package id.co.pgi.onekafalah.originasi.app;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import id.co.pgi.onekafalah.originasi.domain.audit.AuditTrail;
import id.co.pgi.onekafalah.originasi.domain.permohonan.AsalData;
import id.co.pgi.onekafalah.originasi.domain.permohonan.Kanal;
import id.co.pgi.onekafalah.originasi.domain.permohonan.Permohonan;
import id.co.pgi.onekafalah.originasi.domain.permohonan.StatusPermohonan;
import id.co.pgi.onekafalah.originasi.domain.persetujuan.Keputusan;
import id.co.pgi.onekafalah.originasi.domain.persetujuan.Persetujuan;
import id.co.pgi.onekafalah.originasi.domain.pks.PksParamsTest;
import id.co.pgi.onekafalah.originasi.infra.outbox.OutboxEvent;
import id.co.pgi.onekafalah.originasi.infra.persistence.AuditTrailRepository;
import id.co.pgi.onekafalah.originasi.infra.persistence.OutboxEventRepository;
import id.co.pgi.onekafalah.originasi.infra.persistence.PermohonanRepository;
import id.co.pgi.onekafalah.originasi.infra.persistence.PersetujuanRepository;
import id.co.pgi.onekafalah.originasi.infra.security.CurrentUser;
import id.co.pgi.onekafalah.originasi.infra.security.UserContext;
import id.co.pgi.onekafalah.originasi.infra.workflow.PersetujuanWorkflow;
import id.co.pgi.onekafalah.originasi.infra.workflow.PersetujuanWorkflow.TugasAktif;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class TugasServiceTest {

	private final JsonMapper mapper = JsonMapper.builder().build();
	private final PersetujuanWorkflow workflow = mock();
	private final PermohonanRepository permohonanRepository = mock();
	private final PersetujuanRepository persetujuanRepository = mock();
	private final PksService pksService = mock();
	private final AuditTrailRepository auditRepository = mock();
	private final OutboxEventRepository outboxRepository = mock();
	private TugasService service;
	private Permohonan permohonan;

	@BeforeEach
	void setUp() {
		var clock = PermohonanServiceTest.CLOCK;
		permohonan = Permohonan.baru(new Permohonan.Data("PRM/JKT/2026/000013", 1L, 10L, Kanal.WEB, "CBC", "JKT",
				AsalData.BARU, "3273012003900002", "Siti Rahmawati", "CIF-A-1", "IFG-ID-A", new BigDecimal("1200000000"),
				36, new BigDecimal("0.10"), LocalDate.of(2026, 12, 8), new BigDecimal("900000000"),
				new BigDecimal("20000000"), new BigDecimal("10000"), new BigDecimal("50000"),
				new BigDecimal("20060000"), "[]", StatusPermohonan.MENUNGGU_PERSETUJUAN, "maker.jkt",
				OffsetDateTime.now(clock)));
		ReflectionTestUtils.setField(permohonan, "id", 13L);
		when(permohonanRepository.findById(13L)).thenReturn(Optional.of(permohonan));
		when(permohonanRepository.save(any())).thenAnswer(i -> i.getArgument(0));
		when(persetujuanRepository.save(any())).thenAnswer(i -> i.getArgument(0));
		when(auditRepository.save(any())).thenAnswer(i -> i.getArgument(0));
		when(outboxRepository.save(any())).thenAnswer(i -> i.getArgument(0));
		when(pksService.snapshotVersi(10L))
			.thenReturn(new PksService.VersiSnapshot(10L, 1, mapper.readTree(PksParamsTest.PKS_001)));
		service = new TugasService(workflow, permohonanRepository, persetujuanRepository, pksService,
				new AuditService(auditRepository, clock), new OutboxWriter(outboxRepository, mapper, clock), mapper,
				clock);
	}

	@AfterEach
	void tearDown() {
		UserContext.clear();
	}

	private TugasAktif tugas(String taskId, int level, String jabatan) {
		TugasAktif t = new TugasAktif(taskId, "pi-1", 13L, "PRM/JKT/2026/000013", level, jabatan,
				new BigDecimal("900000000.00"), OffsetDateTime.now(PermohonanServiceTest.CLOCK));
		when(workflow.tugas(taskId)).thenReturn(Optional.of(t));
		return t;
	}

	@Test
	void setujuLevelSebelumTerakhirTetapMenunggu() {
		UserContext.set(CurrentUser.fromHeaders("checker.jkt", "CHECKER_CABANG"));
		TugasAktif t = tugas("t1", 1, "CHECKER_CABANG");
		when(workflow.selesaikan(t, Keputusan.SETUJU)).thenReturn(false);

		var hasil = service.selesai("t1", Keputusan.SETUJU, "ok");

		assertThat(hasil.statusPermohonan()).isEqualTo(StatusPermohonan.MENUNGGU_PERSETUJUAN);
		assertThat(hasil.prosesSelesai()).isFalse();
		ArgumentCaptor<Persetujuan> row = ArgumentCaptor.forClass(Persetujuan.class);
		verify(persetujuanRepository).save(row.capture());
		assertThat(row.getValue().getLevel()).isEqualTo(1);
		assertThat(row.getValue().getJabatan()).isEqualTo("CHECKER_CABANG");
		assertThat(row.getValue().getDiputusOleh()).isEqualTo("checker.jkt");
		ArgumentCaptor<AuditTrail> audit = ArgumentCaptor.forClass(AuditTrail.class);
		verify(auditRepository).save(audit.capture());
		assertThat(audit.getValue().getAksi()).isEqualTo("PERSETUJUAN_SETUJU");
		assertThat(audit.getValue().getEntitasId()).isEqualTo("13");
		verifyNoInteractions(outboxRepository);
	}

	@Test
	void setujuLevelTerakhirDisetujuiDanOutboxDenganParamsVersiSubmit() {
		UserContext.set(CurrentUser.fromHeaders("kawil.jabar", "KEPALA_WILAYAH"));
		TugasAktif t = tugas("t3", 3, "KEPALA_WILAYAH");
		when(workflow.selesaikan(t, Keputusan.SETUJU)).thenReturn(true);

		var hasil = service.selesai("t3", Keputusan.SETUJU, null);

		assertThat(hasil.statusPermohonan()).isEqualTo(StatusPermohonan.DISETUJUI);
		assertThat(permohonan.getStatus()).isEqualTo(StatusPermohonan.DISETUJUI);
		ArgumentCaptor<OutboxEvent> outbox = ArgumentCaptor.forClass(OutboxEvent.class);
		verify(outboxRepository).save(outbox.capture());
		assertThat(outbox.getValue().getTopic()).isEqualTo("penjaminan.disetujui");
		JsonNode d = mapper.readTree(outbox.getValue().getPayload()).path("data");
		assertThat(d.path("permohonanId").asLong()).isEqualTo(13L);
		assertThat(d.path("jenis").asString()).isEqualTo("CBC");
		assertThat(d.path("pksVersi").asInt()).isEqualTo(1);
		assertThat(d.path("nilaiPenjaminan").decimalValue()).isEqualByComparingTo("900000000");
		assertThat(d.path("coverage").decimalValue()).isEqualByComparingTo("0.75");
	}

	@Test
	void tolakDiLevel2MenghentikanProsesDitolakTanpaOutbox() {
		UserContext.set(CurrentUser.fromHeaders("kacab.jkt", "KEPALA_CABANG"));
		TugasAktif t = tugas("t2", 2, "KEPALA_CABANG");
		when(workflow.selesaikan(t, Keputusan.TOLAK)).thenReturn(true);

		var hasil = service.selesai("t2", Keputusan.TOLAK, "Agunan kurang");

		assertThat(hasil.statusPermohonan()).isEqualTo(StatusPermohonan.DITOLAK);
		assertThat(hasil.prosesSelesai()).isTrue();
		verifyNoInteractions(outboxRepository);
		ArgumentCaptor<AuditTrail> audit = ArgumentCaptor.forClass(AuditTrail.class);
		verify(auditRepository).save(audit.capture());
		assertThat(audit.getValue().getAksi()).isEqualTo("PERSETUJUAN_TOLAK");
		assertThat(mapper.readTree(audit.getValue().getSesudah()).path("status").asString()).isEqualTo("DITOLAK");
		assertThat(mapper.readTree(audit.getValue().getSebelum()).path("status").asString())
			.isEqualTo("MENUNGGU_PERSETUJUAN");
	}

	@Test
	void roleTidakSesuaiDitolak403TanpaPerubahan() {
		UserContext.set(CurrentUser.fromHeaders("checker.jkt", "CHECKER_CABANG"));
		tugas("t2", 2, "KEPALA_CABANG");

		assertThatThrownBy(() -> service.selesai("t2", Keputusan.SETUJU, null))
			.isInstanceOfSatisfying(ResponseStatusException.class,
					ex -> assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN));
		verify(workflow, never()).selesaikan(any(), any());
		verifyNoInteractions(persetujuanRepository, auditRepository);
	}

	@Test
	void tanpaXUser401DanTugasTidakAda404() {
		assertThatThrownBy(() -> service.selesai("t1", Keputusan.SETUJU, null))
			.isInstanceOfSatisfying(ResponseStatusException.class,
					ex -> assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED));

		UserContext.set(CurrentUser.fromHeaders("checker.jkt", "CHECKER_CABANG"));
		when(workflow.tugas(anyString())).thenReturn(Optional.empty());
		assertThatThrownBy(() -> service.selesai("x", Keputusan.SETUJU, null))
			.isInstanceOfSatisfying(ResponseStatusException.class,
					ex -> assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
	}

	@Test
	void inboxMemakaiRoleParameterAtauHeader() {
		when(workflow.tugasUntuk(eq("KEPALA_CABANG"))).thenReturn(List.of(new TugasAktif("t2", "pi-1", 13L,
				"PRM/JKT/2026/000013", 2, "KEPALA_CABANG", new BigDecimal("900000000.00"), null)));

		assertThat(service.inbox("kepala_cabang")).singleElement()
			.satisfies(v -> assertThat(v.nilaiPenjaminan()).isEqualByComparingTo("900000000"));

		UserContext.set(CurrentUser.fromHeaders("kacab.jkt", "KEPALA_CABANG"));
		assertThat(service.inbox(null)).hasSize(1);
	}
}
