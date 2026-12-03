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
import id.co.pgi.onekafalah.originasi.domain.matriks.LevelKewenangan;
import id.co.pgi.onekafalah.originasi.domain.matriks.MatriksKewenanganPolicy;
import id.co.pgi.onekafalah.originasi.domain.permohonan.AsalData;
import id.co.pgi.onekafalah.originasi.domain.permohonan.BlacklistShs;
import id.co.pgi.onekafalah.originasi.domain.permohonan.Kanal;
import id.co.pgi.onekafalah.originasi.domain.permohonan.Permohonan;
import id.co.pgi.onekafalah.originasi.domain.permohonan.StatusPermohonan;
import id.co.pgi.onekafalah.originasi.domain.pks.Mitra;
import id.co.pgi.onekafalah.originasi.domain.pks.Pks;
import id.co.pgi.onekafalah.originasi.domain.pks.PksParamsTest;
import id.co.pgi.onekafalah.originasi.infra.ifgid.IfgIdClient;
import id.co.pgi.onekafalah.originasi.infra.ijk.SertifikatIjkClient;
import id.co.pgi.onekafalah.originasi.infra.ijk.SertifikatIjkClient.HitungResponse;
import id.co.pgi.onekafalah.originasi.infra.outbox.OutboxEvent;
import id.co.pgi.onekafalah.originasi.infra.persistence.AuditTrailRepository;
import id.co.pgi.onekafalah.originasi.infra.persistence.BlacklistShsRepository;
import id.co.pgi.onekafalah.originasi.infra.persistence.NomorUrutRepository;
import id.co.pgi.onekafalah.originasi.infra.persistence.OutboxEventRepository;
import id.co.pgi.onekafalah.originasi.infra.persistence.PermohonanRepository;
import id.co.pgi.onekafalah.originasi.infra.persistence.PersetujuanRepository;
import id.co.pgi.onekafalah.originasi.infra.persistence.PksRepository;
import id.co.pgi.onekafalah.originasi.infra.rules.PermohonanRulesEngine;
import id.co.pgi.onekafalah.originasi.infra.security.CurrentUser;
import id.co.pgi.onekafalah.originasi.infra.security.UserContext;
import id.co.pgi.onekafalah.originasi.infra.workflow.PersetujuanWorkflow;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class PermohonanServiceTest {

	static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-08T02:30:00Z"), ZoneId.of("Asia/Jakarta"));
	static final PermohonanRulesEngine RULES = new PermohonanRulesEngine();

	private final JsonMapper mapper = JsonMapper.builder().build();
	private final PksService pksService = mock();
	private final PksRepository pksRepository = mock();
	private final SertifikatIjkClient ijkClient = mock();
	private final IfgIdClient ifgIdClient = mock();
	private final PermohonanRepository permohonanRepository = mock();
	private final BlacklistShsRepository blacklistRepository = mock();
	private final NomorUrutRepository nomorUrut = mock();
	private final AuditTrailRepository auditRepository = mock();
	private final OutboxEventRepository outboxRepository = mock();
	private final MatriksService matriksService = mock();
	private final PersetujuanWorkflow workflow = mock();
	private final PersetujuanRepository persetujuanRepository = mock();
	private final TransactionTemplate tx = mock();
	/** Seed matriks PENJAMINAN (docs/01 §6.2). */
	static final List<LevelKewenangan> MATRIKS_PENJAMINAN = List.of(
			new LevelKewenangan(1, "CHECKER_CABANG", BigDecimal.ZERO),
			new LevelKewenangan(2, "KEPALA_CABANG", BigDecimal.ZERO),
			new LevelKewenangan(3, "KEPALA_WILAYAH", new BigDecimal("750000000")),
			new LevelKewenangan(4, "DIREKSI", new BigDecimal("2500000000")));
	private final Mitra bsn = new Mitra(1L, "BSN", "Bank Syariah Nusantara (dummy)", "BANK_SYARIAH");
	private PermohonanService service;

	@BeforeEach
	@SuppressWarnings("unchecked")
	void setUp() {
		UserContext.set(CurrentUser.fromHeaders("mitra.bsn", "MITRA"));
		when(pksRepository.findWithMitraProduk(1L)).thenReturn(Optional.of(
				new Pks(1L, "PKS-001", bsn, null, LocalDate.of(2026, 1, 1), LocalDate.of(2027, 12, 31))));
		when(pksService.aktif(1L)).thenReturn(new PksService.PksAktif(1L, "PKS-001", 10L, 1, LocalDate.of(2026, 1, 1),
				LocalDate.of(2026, 1, 1), LocalDate.of(2027, 12, 31), mapper.readTree(PksParamsTest.PKS_001)));
		when(ijkClient.hitung(any())).thenAnswer(i -> {
			BigDecimal plafond = ((SertifikatIjkClient.HitungRequest) i.getArgument(0)).plafond();
			return new HitungResponse(plafond.multiply(new BigDecimal("0.75")), new BigDecimal("4836520"),
					new BigDecimal("10000"), new BigDecimal("50000"), new BigDecimal("4896520"), List.of());
		});
		when(ifgIdClient.buatCif(anyString(), anyString()))
			.thenReturn(new IfgIdClient.CifResult("CIF-A-20261208-0001", "IFG-ID-A", "http://wiremock-ifgid:8080/a/ifgid/v1/cif"));
		when(permohonanRepository.totalNilaiPenjaminan(eq(1L), any())).thenReturn(BigDecimal.ZERO);
		when(blacklistRepository.findById(anyString())).thenReturn(Optional.empty());
		when(nomorUrut.berikutnya("PRM/JKT/2026")).thenReturn(12L);
		when(permohonanRepository.save(any())).thenAnswer(i -> i.getArgument(0));
		when(auditRepository.save(any())).thenAnswer(i -> i.getArgument(0));
		when(outboxRepository.save(any())).thenAnswer(i -> i.getArgument(0));
		when(matriksService.levels(eq("PENJAMINAN"), any()))
			.thenAnswer(i -> MatriksKewenanganPolicy.levels(MATRIKS_PENJAMINAN, i.getArgument(1)));
		when(workflow.mulai(any(), anyString(), any(), any())).thenReturn("pi-1");
		when(tx.execute(any())).thenAnswer(i -> ((TransactionCallback<?>) i.getArgument(0)).doInTransaction(null));
		service = new PermohonanService(pksService, pksRepository,
				new PreviewPermohonanService(pksService, ijkClient, mapper), ifgIdClient, RULES, permohonanRepository,
				blacklistRepository, nomorUrut, new AuditService(auditRepository, CLOCK),
				new OutboxWriter(outboxRepository, mapper, CLOCK), matriksService, workflow, persetujuanRepository, tx,
				mapper, CLOCK);
	}

	@AfterEach
	void tearDown() {
		UserContext.clear();
	}

	private static PermohonanService.SubmitInput input(String nik, String plafond) {
		return new PermohonanService.SubmitInput(1L, nik, "Ahmad Fauzi", new BigDecimal(plafond), 24,
				new BigDecimal("0.10"), LocalDate.of(2026, 12, 8), AsalData.BARU, "jkt");
	}

	@Test
	void kasusACacDisetujuiDenganOutboxPenjaminanDisetujui() {
		var v = service.submitWeb(input("3273011505850001", "300000000"));

		assertThat(v.status()).isEqualTo(StatusPermohonan.DISETUJUI);
		assertThat(v.jenis()).isEqualTo("CAC");
		assertThat(v.nomor()).isEqualTo("PRM/JKT/2026/000012");
		assertThat(v.cif()).isEqualTo("CIF-A-20261208-0001");
		assertThat(v.cifSumber()).isEqualTo("IFG-ID-A");
		assertThat(v.pksVersi()).isEqualTo(1);
		assertThat(v.kanal()).isEqualTo(Kanal.WEB);
		assertThat(v.hasilRules()).hasSize(6).allMatch(h -> h.lulus());

		ArgumentCaptor<OutboxEvent> outbox = ArgumentCaptor.forClass(OutboxEvent.class);
		verify(outboxRepository).save(outbox.capture());
		assertThat(outbox.getValue().getTopic()).isEqualTo("penjaminan.disetujui");
		JsonNode env = mapper.readTree(outbox.getValue().getPayload());
		assertThat(env.path("eventType").asString()).isEqualTo("PenjaminanDisetujui");
		JsonNode d = env.path("data");
		assertThat(d.path("nomorPermohonan").asString()).isEqualTo("PRM/JKT/2026/000012");
		assertThat(d.path("pksVersi").asInt()).isEqualTo(1);
		assertThat(d.path("terjamin").path("cif").asString()).isEqualTo("CIF-A-20261208-0001");
		assertThat(d.path("coverage").decimalValue()).isEqualByComparingTo("0.75");
		assertThat(d.path("nilaiPenjaminan").decimalValue()).isEqualByComparingTo("225000000");
		assertThat(d.path("tanggalMulai").asString()).isEqualTo("2026-12-08");
		assertThat(d.path("tanggalAkhir").asString()).isEqualTo("2028-12-08");
		assertThat(d.path("formatNomorSertifikat").asString()).isEqualTo("SK/{CABANG}/{YYYY}{MM}/{SEQ6}");
		assertThat(d.path("klaimParams").path("minHariTunggakanKlaim").asInt()).isEqualTo(90);

		ArgumentCaptor<AuditTrail> audit = ArgumentCaptor.forClass(AuditTrail.class);
		verify(auditRepository).save(audit.capture());
		assertThat(audit.getValue().getEntitas()).isEqualTo("PERMOHONAN");
		assertThat(audit.getValue().getPengguna()).isEqualTo("mitra.bsn");
	}

	@Test
	void kasusB1Koma2MiliarCbcMenungguPersetujuanTanpaOutbox() {
		var v = service.submitWeb(input("3273011505850001", "1200000000"));
		assertThat(v.status()).isEqualTo(StatusPermohonan.MENUNGGU_PERSETUJUAN);
		assertThat(v.jenis()).isEqualTo("CBC");
		verifyNoInteractions(outboxRepository);

		// Nilai penjaminan 900 jt > 750 jt → level 1–3 (checker → kacab → kawil), bukan DIREKSI.
		@SuppressWarnings("unchecked")
		ArgumentCaptor<List<LevelKewenangan>> levels = ArgumentCaptor.forClass(List.class);
		verify(workflow).mulai(any(), eq("PRM/JKT/2026/000012"), any(), levels.capture());
		assertThat(levels.getValue()).extracting(LevelKewenangan::jabatan)
			.containsExactly("CHECKER_CABANG", "KEPALA_CABANG", "KEPALA_WILAYAH");
		ArgumentCaptor<Permohonan> simpan = ArgumentCaptor.forClass(Permohonan.class);
		verify(permohonanRepository, org.mockito.Mockito.atLeastOnce()).save(simpan.capture());
		assertThat(simpan.getValue().getProcessInstanceId()).isEqualTo("pi-1");
	}

	@Test
	void cacTidakMemulaiProsesPersetujuan() {
		service.submitWeb(input("3273011505850001", "300000000"));
		verifyNoInteractions(workflow, matriksService);
	}

	@Test
	void nikBlacklistDitolakSistemR05() {
		BlacklistShs b = mock();
		when(b.getNik()).thenReturn("3273010101800009");
		when(b.getSaldoShs()).thenReturn(new BigDecimal("45000000"));
		when(blacklistRepository.findById("3273010101800009")).thenReturn(Optional.of(b));

		var v = service.submitWeb(input("3273010101800009", "300000000"));

		assertThat(v.status()).isEqualTo(StatusPermohonan.DITOLAK_SISTEM);
		assertThat(v.hasilRules()).filteredOn(h -> !h.lulus()).extracting(h -> h.kode()).containsExactly("R05");
		verifyNoInteractions(outboxRepository);
	}

	@Test
	void h2hHanyaUntukPksMilikMitra() {
		Mitra bas = new Mitra(2L, "BAS", "BPRS Amanah Sejahtera (dummy)", "BPRS");
		assertThatThrownBy(() -> service.submitH2h(input("3273011505850001", "300000000"), bas))
			.isInstanceOfSatisfying(ResponseStatusException.class,
					ex -> assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN));
		verify(ifgIdClient, never()).buatCif(anyString(), anyString());

		var v = service.submitH2h(input("3273011505850001", "300000000"), bsn);
		assertThat(v.kanal()).isEqualTo(Kanal.H2H);
		assertThat(v.dibuatOleh()).isEqualTo("h2h.bsn");
	}

	@Test
	void webTanpaXUserDitolak401() {
		UserContext.set(CurrentUser.ANONYMOUS_USER);
		assertThatThrownBy(() -> service.submitWeb(input("3273011505850001", "300000000")))
			.isInstanceOfSatisfying(ResponseStatusException.class,
					ex -> assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED));
	}
}
