package id.co.pgi.onekafalah.originasi.app;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import id.co.pgi.onekafalah.originasi.domain.audit.AuditTrail;
import id.co.pgi.onekafalah.originasi.domain.koneksi.HasilUji;
import id.co.pgi.onekafalah.originasi.domain.koneksi.Koneksi;
import id.co.pgi.onekafalah.originasi.domain.koneksi.KoneksiAktif;
import id.co.pgi.onekafalah.originasi.domain.koneksi.KoneksiRiwayat;
import id.co.pgi.onekafalah.originasi.domain.konfigurasi.KonfigurasiDraft;
import id.co.pgi.onekafalah.originasi.domain.konfigurasi.StatusDraft;
import id.co.pgi.onekafalah.originasi.domain.konfigurasi.TipeKonfigurasi;
import id.co.pgi.onekafalah.originasi.infra.persistence.AuditTrailRepository;
import id.co.pgi.onekafalah.originasi.infra.persistence.KoneksiRepository;
import id.co.pgi.onekafalah.originasi.infra.persistence.KoneksiRiwayatRepository;
import id.co.pgi.onekafalah.originasi.infra.persistence.KonfigurasiDraftRepository;
import id.co.pgi.onekafalah.originasi.infra.security.CurrentUser;
import id.co.pgi.onekafalah.originasi.infra.security.UserContext;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class KoneksiServiceTest {

	private final JsonMapper mapper = JsonMapper.builder().build();
	private final KoneksiRepository repository = mock();
	private final KoneksiRiwayatRepository riwayatRepository = mock();
	private final KonfigurasiDraftRepository draftRepository = mock();
	private final AuditTrailRepository auditRepository = mock();
	private final KoneksiTester tester = mock();
	private KoneksiService service;
	private KoneksiConfigApplier applier;
	private Koneksi ods;

	@BeforeEach
	void setUp() {
		when(auditRepository.save(any())).thenAnswer(i -> i.getArgument(0));
		when(draftRepository.save(any())).thenAnswer(i -> i.getArgument(0));
		service = new KoneksiService(repository, draftRepository, tester,
				new AuditService(auditRepository, KonfigurasiServiceTest.CLOCK), mapper, KonfigurasiServiceTest.CLOCK,
				mock(PlatformTransactionManager.class), Set.of("ODS_PASSWORD"));
		applier = new KoneksiConfigApplier(repository, riwayatRepository, service, mapper);
		ods = mock();
		when(ods.getKode()).thenReturn("ODS_SOURCE");
		when(ods.getNama()).thenReturn("Sumber data existing (ODS)");
		when(ods.getTipe()).thenReturn("DATABASE");
		when(ods.getUrl()).thenReturn("jdbc:postgresql://postgres:5432/ods_jpas");
		when(ods.getUsername()).thenReturn("onekafalah");
		when(ods.getSecretRef()).thenReturn("ODS_PASSWORD");
		when(ods.getTimeoutMs()).thenReturn(5000);
		when(ods.getRetry()).thenReturn(1);
		when(ods.getVersi()).thenReturn(1);
		when(repository.findById("ODS_SOURCE")).thenReturn(Optional.of(ods));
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

	private KonfigurasiDraft draftJamsyar() {
		login("admin.konfig", "ADMIN_KONFIGURASI");
		service.buatDraft("ODS_SOURCE", new KoneksiService.DraftRequest("jdbc:postgresql://postgres:5432/ods_jamsyar",
				null, null, null, null, "pindah ODS"));
		ArgumentCaptor<KonfigurasiDraft> c = ArgumentCaptor.forClass(KonfigurasiDraft.class);
		verify(draftRepository).save(c.capture());
		return c.getValue();
	}

	@Test
	void draftMenggabungkanFieldKosongDenganKoneksiAktif() {
		KonfigurasiDraft d = draftJamsyar();
		JsonNode p = mapper.readTree(d.getPayload());
		assertThat(p.path("url").asString()).endsWith("/ods_jamsyar");
		assertThat(p.path("username").asString()).isEqualTo("onekafalah");
		assertThat(p.path("secretRef").asString()).isEqualTo("ODS_PASSWORD");
		assertThat(p.path("timeoutMs").asInt()).isEqualTo(5000);
		assertThat(mapper.readTree(d.getSebelum()).path("url").asString()).endsWith("/ods_jpas");
		assertThat(d.getTipe()).isEqualTo(TipeKonfigurasi.KONEKSI);
		verify(auditRepository).save(any(AuditTrail.class));
	}

	@Test
	void draftOlehBukanMaker403DanUrlTidakValid400() {
		login("approver.konfig", "APPROVER_KONFIGURASI");
		assertThatThrownBy(() -> service.buatDraft("ODS_SOURCE",
				new KoneksiService.DraftRequest("jdbc:postgresql://postgres:5432/ods_jamsyar", null, null, null, null,
						null)))
			.satisfies(ex -> assertThat(status(ex)).isEqualTo(HttpStatus.FORBIDDEN));
		login("admin.konfig", "ADMIN_KONFIGURASI");
		assertThatThrownBy(() -> service.buatDraft("ODS_SOURCE",
				new KoneksiService.DraftRequest("jdbc:h2:mem:x", null, null, null, null, null)))
			.satisfies(ex -> assertThat(status(ex)).isEqualTo(HttpStatus.BAD_REQUEST));
		assertThatThrownBy(() -> service.buatDraft("XXX", new KoneksiService.DraftRequest(null, null, null, null, null,
				null)))
			.satisfies(ex -> assertThat(status(ex)).isEqualTo(HttpStatus.NOT_FOUND));
	}

	@Test
	void testMenyimpanHasilDiDraftDanAudit() {
		KonfigurasiDraft d = draftJamsyar();
		d.submit();
		when(draftRepository.findById(5L)).thenReturn(Optional.of(d));
		when(draftRepository.findForUpdate(5L)).thenReturn(Optional.of(d));
		when(tester.uji(any())).thenReturn(new HasilUji(true, 42, "OK", OffsetDateTime.now(KonfigurasiServiceTest.CLOCK)));

		login("approver.konfig", "APPROVER_KONFIGURASI");
		assertThat(service.uji(5L).sukses()).isTrue();

		ArgumentCaptor<KoneksiAktif> spec = ArgumentCaptor.forClass(KoneksiAktif.class);
		verify(tester).uji(spec.capture());
		assertThat(spec.getValue().url()).endsWith("/ods_jamsyar");
		assertThat(spec.getValue().tipe()).isEqualTo("DATABASE");
		assertThat(mapper.readTree(d.getHasilUji()).path("sukses").asBoolean()).isTrue();
	}

	@Test
	void testDraftYangSudahDiputus409DanTanpaRole403() {
		KonfigurasiDraft d = draftJamsyar();
		d.tolak("approver.konfig", OffsetDateTime.now(KonfigurasiServiceTest.CLOCK), "tidak");
		when(draftRepository.findById(5L)).thenReturn(Optional.of(d));
		assertThatThrownBy(() -> service.uji(5L)).satisfies(ex -> assertThat(status(ex)).isEqualTo(HttpStatus.CONFLICT));
		login("maker.jkt", "MAKER_CABANG");
		assertThatThrownBy(() -> service.uji(5L))
			.satisfies(ex -> assertThat(status(ex)).isEqualTo(HttpStatus.FORBIDDEN));
		verify(tester, never()).uji(any());
	}

	@Test
	void approveDitolak409BilaBelumDitesAtauTestGagal() {
		KonfigurasiDraft d = draftJamsyar();
		OffsetDateTime t = OffsetDateTime.now(KonfigurasiServiceTest.CLOCK);
		assertThatThrownBy(() -> applier.terapkan(d, "approver.konfig", t))
			.satisfies(ex -> assertThat(status(ex)).isEqualTo(HttpStatus.CONFLICT));
		d.setHasilUji("{\"sukses\":false,\"latencyMs\":5000,\"pesan\":\"timeout\"}");
		assertThatThrownBy(() -> applier.terapkan(d, "approver.konfig", t))
			.satisfies(ex -> assertThat(status(ex)).isEqualTo(HttpStatus.CONFLICT));
		verify(ods, never()).terapkan(any(), any(), any());
	}

	@Test
	void approveSetelahTestSuksesMenerapkanDraftDanMenyimpanVersiLama() {
		KonfigurasiDraft d = draftJamsyar();
		OffsetDateTime t = OffsetDateTime.now(KonfigurasiServiceTest.CLOCK);
		d.setHasilUji("{\"sukses\":true,\"latencyMs\":12,\"pesan\":\"OK\",\"diujiPada\":\""
				+ t.minusMinutes(9) + "\"}");

		ConfigApplier.Hasil hasil = applier.terapkan(d, "approver.konfig", t);

		ArgumentCaptor<KoneksiAktif> baru = ArgumentCaptor.forClass(KoneksiAktif.class);
		verify(ods).terapkan(baru.capture(), org.mockito.ArgumentMatchers.eq("approver.konfig"),
				org.mockito.ArgumentMatchers.eq(t));
		assertThat(baru.getValue().url()).endsWith("/ods_jamsyar");
		ArgumentCaptor<KoneksiRiwayat> riwayat = ArgumentCaptor.forClass(KoneksiRiwayat.class);
		verify(riwayatRepository).save(riwayat.capture());
		assertThat(riwayat.getValue().getVersi()).isEqualTo(1);
		assertThat(riwayat.getValue().getSnapshot()).contains("ods_jpas");
		assertThat(hasil.kode()).isEqualTo("ODS_SOURCE");
		assertThat(hasil.sebelumJson()).contains("ods_jpas");
	}

	@Test
	void approveDitolak409BilaTestLebihDari10Menit() {
		KonfigurasiDraft d = draftJamsyar();
		OffsetDateTime t = OffsetDateTime.now(KonfigurasiServiceTest.CLOCK);
		d.setHasilUji("{\"sukses\":true,\"latencyMs\":12,\"pesan\":\"OK\",\"diujiPada\":\""
				+ t.minusMinutes(11) + "\"}");
		assertThatThrownBy(() -> applier.terapkan(d, "approver.konfig", t))
			.satisfies(ex -> assertThat(status(ex)).isEqualTo(HttpStatus.CONFLICT))
			.hasMessageContaining("10 menit");
		verify(ods, never()).terapkan(any(), any(), any());
	}

	@Test
	void daftarMenyertakanDraftTerbukaTerbaru() {
		KonfigurasiDraft d = draftJamsyar();
		d.setHasilUji("{\"sukses\":true,\"latencyMs\":12,\"pesan\":\"OK\"}");
		when(repository.findAll()).thenReturn(List.of(ods));
		when(draftRepository.cari(null, TipeKonfigurasi.KONEKSI)).thenReturn(List.of(d));

		KoneksiService.KoneksiView v = service.daftar().getFirst();
		assertThat(v.status()).isEqualTo("AKTIF");
		assertThat(v.draftStatus()).isEqualTo(StatusDraft.DRAFT);
		assertThat(v.testTerakhir().path("sukses").asBoolean()).isTrue();
		assertThat(v.draft()).hasSize(1);
	}
}
