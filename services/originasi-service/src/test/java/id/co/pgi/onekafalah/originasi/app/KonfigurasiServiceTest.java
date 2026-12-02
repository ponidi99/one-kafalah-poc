package id.co.pgi.onekafalah.originasi.app;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import id.co.pgi.onekafalah.originasi.domain.audit.AuditTrail;
import id.co.pgi.onekafalah.originasi.domain.konfigurasi.KonfigurasiDraft;
import id.co.pgi.onekafalah.originasi.domain.konfigurasi.StatusDraft;
import id.co.pgi.onekafalah.originasi.domain.konfigurasi.TipeKonfigurasi;
import id.co.pgi.onekafalah.originasi.infra.outbox.OutboxEvent;
import id.co.pgi.onekafalah.originasi.infra.persistence.AuditTrailRepository;
import id.co.pgi.onekafalah.originasi.infra.persistence.KonfigurasiDraftRepository;
import id.co.pgi.onekafalah.originasi.infra.persistence.OutboxEventRepository;
import id.co.pgi.onekafalah.originasi.infra.security.CurrentUser;
import id.co.pgi.onekafalah.originasi.infra.security.UserContext;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class KonfigurasiServiceTest {

	static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-08T02:30:00Z"), ZoneId.of("Asia/Jakarta"));

	private final JsonMapper mapper = JsonMapper.builder().build();
	private final KonfigurasiDraftRepository draftRepository = mock();
	private final AuditTrailRepository auditRepository = mock();
	private final OutboxEventRepository outboxRepository = mock();
	private final ConfigApplier pksApplier = mock();
	private final ApplicationEventPublisher events = mock();
	private KonfigurasiService service;
	private KonfigurasiDraft draft;

	@BeforeEach
	void setUp() {
		when(pksApplier.tipe()).thenReturn(TipeKonfigurasi.PKS);
		when(auditRepository.save(any())).thenAnswer(i -> i.getArgument(0));
		when(outboxRepository.save(any())).thenAnswer(i -> i.getArgument(0));
		service = new KonfigurasiService(draftRepository, List.of(pksApplier), new AuditService(auditRepository, CLOCK),
				new OutboxWriter(outboxRepository, mapper, CLOCK), events, mapper, CLOCK);
		draft = KonfigurasiDraft.baru(TipeKonfigurasi.PKS, "1", "{\"params\":{}}", "{\"versi\":1}", "admin.konfig",
				"ubah tarif", OffsetDateTime.now(CLOCK));
		when(draftRepository.findForUpdate(7L)).thenReturn(Optional.of(draft));
	}

	@AfterEach
	void clear() {
		UserContext.clear();
	}

	private static void login(String user, String... roles) {
		UserContext.set(new CurrentUser(user, Set.of(roles)));
	}

	private static HttpStatus status(Throwable ex) {
		return HttpStatus.valueOf(((ResponseStatusException) ex).getStatusCode().value());
	}

	@Test
	void submitOlehMakerMengubahStatus() {
		login("admin.konfig", "ADMIN_KONFIGURASI");
		assertThat(service.submit(7L).status()).isEqualTo(StatusDraft.MENUNGGU_PERSETUJUAN);
		verify(auditRepository).save(any());
	}

	@Test
	void submitTanpaRoleMakerDitolak403() {
		login("maker.jkt", "MAKER_CABANG");
		assertThatThrownBy(() -> service.submit(7L)).satisfies(ex -> assertThat(status(ex)).isEqualTo(HttpStatus.FORBIDDEN));
	}

	@Test
	void approverTidakBolehSamaDenganPembuat() {
		draft.submit();
		login("admin.konfig", "ADMIN_KONFIGURASI", "APPROVER_KONFIGURASI");
		assertThatThrownBy(() -> service.approve(7L))
			.satisfies(ex -> assertThat(status(ex)).isEqualTo(HttpStatus.FORBIDDEN))
			.hasMessageContaining("Maker-checker");
		verify(pksApplier, never()).terapkan(any(), any(), any());
		verifyNoInteractions(outboxRepository);
	}

	@Test
	void approveTanpaRoleApproverDitolak() {
		draft.submit();
		login("kacab.jkt", "KEPALA_CABANG");
		assertThatThrownBy(() -> service.approve(7L)).satisfies(ex -> assertThat(status(ex)).isEqualTo(HttpStatus.FORBIDDEN));
	}

	@Test
	void approveDraftYangBelumDisubmitKonflik409() {
		login("approver.konfig", "APPROVER_KONFIGURASI");
		assertThatThrownBy(() -> service.approve(7L)).satisfies(ex -> assertThat(status(ex)).isEqualTo(HttpStatus.CONFLICT));
	}

	@Test
	void approveMenerapkanAuditDanOutboxConfigChanged() {
		draft.submit();
		login("approver.konfig", "APPROVER_KONFIGURASI");
		when(pksApplier.terapkan(any(), any(), any()))
			.thenReturn(new ConfigApplier.Hasil("1", 2, "{\"versi\":1}", "{\"versi\":2}"));

		DraftView hasil = service.approve(7L);

		assertThat(hasil.status()).isEqualTo(StatusDraft.DISETUJUI);
		assertThat(hasil.diputusOleh()).isEqualTo("approver.konfig");
		verify(pksApplier).terapkan(draft, "approver.konfig", OffsetDateTime.now(CLOCK));
		verify(events).publishEvent(new KonfigurasiService.ConfigChanged(TipeKonfigurasi.PKS, "1", 2));

		ArgumentCaptor<AuditTrail> audit = ArgumentCaptor.forClass(AuditTrail.class);
		verify(auditRepository).save(audit.capture());
		assertThat(audit.getValue().getAksi()).isEqualTo("APPROVE");
		assertThat(audit.getValue().getEntitas()).isEqualTo("PKS");
		assertThat(audit.getValue().getSebelum()).isEqualTo("{\"versi\":1}");
		assertThat(audit.getValue().getSesudah()).isEqualTo("{\"versi\":2}");
		assertThat(audit.getValue().getPengguna()).isEqualTo("approver.konfig");

		ArgumentCaptor<OutboxEvent> outbox = ArgumentCaptor.forClass(OutboxEvent.class);
		verify(outboxRepository).save(outbox.capture());
		assertThat(outbox.getValue().getTopic()).isEqualTo("config.changed");
		assertThat(outbox.getValue().getKunci()).isEqualTo("PKS:1");
		assertThat(outbox.getValue().getStatus()).isEqualTo(OutboxEvent.BARU);
		JsonNode event = mapper.readTree(outbox.getValue().getPayload());
		assertThat(event.get("eventType").asString()).isEqualTo("ConfigChanged");
		assertThat(event.get("source").asString()).isEqualTo("originasi-service");
		assertThat(event.get("version").asInt()).isEqualTo(1);
		assertThat(event.get("occurredAt").asString()).isEqualTo("2026-12-08T09:30+07:00");
		assertThat(event.get("eventId").asString()).isEqualTo(outbox.getValue().getId().toString());
		assertThat(event.get("correlationId").asString()).isNotBlank();
		assertThat(event.get("data").get("tipe").asString()).isEqualTo("PKS");
		assertThat(event.get("data").get("kode").asString()).isEqualTo("1");
		assertThat(event.get("data").get("versi").asInt()).isEqualTo(2);
	}

	@Test
	void tipeTanpaApplierKonflik() {
		KonfigurasiDraft koneksi = KonfigurasiDraft.baru(TipeKonfigurasi.KONEKSI, "IFG_ID", "{}", null, "admin.konfig",
				null, OffsetDateTime.now(CLOCK));
		koneksi.submit();
		when(draftRepository.findForUpdate(8L)).thenReturn(Optional.of(koneksi));
		login("approver.konfig", "APPROVER_KONFIGURASI");
		assertThatThrownBy(() -> service.approve(8L)).satisfies(ex -> assertThat(status(ex)).isEqualTo(HttpStatus.CONFLICT));
	}

	@Test
	void rejectMenjadiDitolakDenganAudit() {
		draft.submit();
		login("approver.konfig", "APPROVER_KONFIGURASI");

		DraftView hasil = service.reject(7L, "tarif terlalu rendah");

		assertThat(hasil.status()).isEqualTo(StatusDraft.DITOLAK);
		assertThat(hasil.catatan()).isEqualTo("tarif terlalu rendah");
		ArgumentCaptor<AuditTrail> audit = ArgumentCaptor.forClass(AuditTrail.class);
		verify(auditRepository).save(audit.capture());
		assertThat(audit.getValue().getAksi()).isEqualTo("REJECT");
		verifyNoInteractions(outboxRepository);
	}

	@Test
	void draftTidakAda404() {
		login("approver.konfig", "APPROVER_KONFIGURASI");
		assertThatThrownBy(() -> service.approve(99L)).satisfies(ex -> assertThat(status(ex)).isEqualTo(HttpStatus.NOT_FOUND));
	}
}
