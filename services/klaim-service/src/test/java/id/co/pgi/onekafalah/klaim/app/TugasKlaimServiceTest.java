package id.co.pgi.onekafalah.klaim.app;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import id.co.pgi.onekafalah.klaim.domain.jurnal.CoaProperties;
import id.co.pgi.onekafalah.klaim.domain.jurnal.CoaProperties.Akun;
import id.co.pgi.onekafalah.klaim.domain.jurnal.CoaProperties.Pasangan;
import id.co.pgi.onekafalah.klaim.domain.jurnal.JenisTransaksi;
import id.co.pgi.onekafalah.klaim.domain.jurnal.JurnalFah;
import id.co.pgi.onekafalah.klaim.domain.klaim.Klaim;
import id.co.pgi.onekafalah.klaim.domain.klaim.StatusKlaim;
import id.co.pgi.onekafalah.klaim.domain.persetujuan.Keputusan;
import id.co.pgi.onekafalah.klaim.domain.persetujuan.PersetujuanKlaim;
import id.co.pgi.onekafalah.klaim.domain.sertifikat.SertifikatRef;
import id.co.pgi.onekafalah.klaim.infra.persistence.KlaimRepository;
import id.co.pgi.onekafalah.klaim.infra.persistence.NomorUrutRepository;
import id.co.pgi.onekafalah.klaim.infra.persistence.PersetujuanKlaimRepository;
import id.co.pgi.onekafalah.klaim.infra.persistence.SertifikatRefRepository;
import id.co.pgi.onekafalah.klaim.infra.security.CurrentUser;
import id.co.pgi.onekafalah.klaim.infra.security.UserContext;
import id.co.pgi.onekafalah.klaim.infra.workflow.PersetujuanKlaimWorkflow;
import id.co.pgi.onekafalah.klaim.infra.workflow.PersetujuanKlaimWorkflow.TugasAktif;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.json.JsonMapper;

class TugasKlaimServiceTest {

	static final CoaProperties COA = new CoaProperties(
			new Pasangan(new Akun("5.1.1.01", "Beban Klaim"), new Akun("2.1.2.01", "Utang Klaim")));

	private final PersetujuanKlaimWorkflow workflow = mock();
	private final KlaimRepository klaimRepo = mock();
	private final PersetujuanKlaimRepository persetujuanRepo = mock();
	private final SertifikatRefRepository sertifikatRepo = mock();
	private final NomorUrutRepository nomorUrut = mock();
	private final OutboxWriter outbox = mock();
	private final AuditService audit = mock();
	private final Clock clock = Clock.fixed(Instant.parse("2026-12-08T03:00:00Z"), ZoneId.of("Asia/Jakarta"));
	private final TugasKlaimService service = new TugasKlaimService(workflow, klaimRepo, persetujuanRepo,
			sertifikatRepo,
			new ValidasiKlaimService(sertifikatRepo, ValidasiKlaimServiceTest.ENGINE, JsonMapper.builder().build(),
					clock),
			nomorUrut, outbox, COA, audit, clock);

	private final SertifikatRef sertifikat = ValidasiKlaimServiceTest.seed(ValidasiKlaimServiceTest.PARAMS_SEED);
	private final Klaim klaim = new Klaim("KLM/JKT/2026/00001", ValidasiKlaimServiceTest.NOMOR, 3, 95,
			LocalDate.parse("2026-12-03"), new BigDecimal("240000000.00"), new BigDecimal("180000000.00"),
			new BigDecimal("180000000.00"), "[]", true, "maker.jkt", OffsetDateTime.now(clock));

	static TugasAktif tugas(int level, String jabatan) {
		return new TugasAktif("t" + level, "pi-1", 7L, "KLM/JKT/2026/00001", level, jabatan,
				new BigDecimal("180000000.00"), null);
	}

	@BeforeEach
	void setUp() {
		when(klaimRepo.findById(7L)).thenReturn(Optional.of(klaim));
		when(sertifikatRepo.findById(ValidasiKlaimServiceTest.NOMOR)).thenReturn(Optional.of(sertifikat));
		when(nomorUrut.berikutnya("SKK/JKT/2026/{SEQ5}")).thenReturn(1L);
	}

	@AfterEach
	void tearDown() {
		UserContext.clear();
	}

	private void login(String user, String role) {
		UserContext.set(new CurrentUser(user, Set.of(role)));
	}

	@Test
	void pemrakarsaSetujuProsesBerlanjut() {
		login("pemrakarsa.klaim", "PEMRAKARSA_KLAIM");
		when(workflow.tugas("t1")).thenReturn(Optional.of(tugas(1, "PEMRAKARSA_KLAIM")));
		when(workflow.selesaikan(any(), eq(Keputusan.SETUJU))).thenReturn(false);

		var v = service.selesai("t1", Keputusan.SETUJU, null);

		assertThat(v.statusKlaim()).isEqualTo(StatusKlaim.MENUNGGU_PERSETUJUAN);
		assertThat(v.prosesSelesai()).isFalse();
		assertThat(v.nomorSk()).isNull();
		verify(persetujuanRepo).save(any(PersetujuanKlaim.class));
		verify(outbox, never()).tulis(any(), any(), any(), any());
	}

	@Test
	void pemutusTerakhirSetujuTerbitSkJurnalDanSertifikatKlaim() {
		login("pemutus.cabang", "PEMUTUS_CABANG");
		when(workflow.tugas("t2")).thenReturn(Optional.of(tugas(2, "PEMUTUS_CABANG")));
		when(workflow.selesaikan(any(), eq(Keputusan.SETUJU))).thenReturn(true);

		var v = service.selesai("t2", Keputusan.SETUJU, "ok");

		assertThat(v.statusKlaim()).isEqualTo(StatusKlaim.DISETUJUI);
		assertThat(v.nomorSk()).isEqualTo("SKK/JKT/2026/00001");
		assertThat(sertifikat.getStatus()).isEqualTo(SertifikatRef.KLAIM);
		ArgumentCaptor<Object> data = ArgumentCaptor.forClass(Object.class);
		verify(outbox).tulis(eq(OutboxWriter.TOPIC_FAH), eq("KLM/JKT/2026/00001"), eq("JurnalFah"), data.capture());
		JurnalFah j = (JurnalFah) data.getValue();
		assertThat(j.jenisTransaksi()).isEqualTo(JenisTransaksi.UTANG_KLAIM);
		assertThat(j.referensi()).isEqualTo("KLM/JKT/2026/00001");
		assertThat(j.asalData()).isEqualTo("EX_JPAS");
		assertThat(j.baris()).extracting(JurnalFah.Baris::coa).containsExactly("5.1.1.01", "2.1.2.01");
		assertThat(j.baris()).extracting(JurnalFah.Baris::posisi).containsExactly("D", "K");
		assertThat(j.baris()).allSatisfy(b -> assertThat(b.jumlah()).isEqualByComparingTo("180000000"));
		verify(audit).catat(eq("KLAIM"), eq("null"), eq("PERSETUJUAN_SETUJU"), any(), any());
	}

	@Test
	void tolakMenghentikanProses() {
		login("pemrakarsa.klaim", "PEMRAKARSA_KLAIM");
		when(workflow.tugas("t1")).thenReturn(Optional.of(tugas(1, "PEMRAKARSA_KLAIM")));
		when(workflow.selesaikan(any(), eq(Keputusan.TOLAK))).thenReturn(true);

		var v = service.selesai("t1", Keputusan.TOLAK, "dokumen kurang");

		assertThat(v.statusKlaim()).isEqualTo(StatusKlaim.DITOLAK);
		assertThat(sertifikat.getStatus()).isEqualTo(SertifikatRef.AKTIF);
		verify(outbox, never()).tulis(any(), any(), any(), any());
	}

	@Test
	void tolakTanpaCatatan400() {
		login("pemrakarsa.klaim", "PEMRAKARSA_KLAIM");

		assertThatThrownBy(() -> service.selesai("t1", Keputusan.TOLAK, " ")).hasMessageContaining("400");
	}

	@Test
	void roleBerbeda403() {
		login("maker.jkt", "MAKER_CABANG");
		when(workflow.tugas("t1")).thenReturn(Optional.of(tugas(1, "PEMRAKARSA_KLAIM")));

		assertThatThrownBy(() -> service.selesai("t1", Keputusan.SETUJU, null)).hasMessageContaining("403");
		verify(workflow, never()).selesaikan(any(), any());
	}

	@Test
	void inboxMemakaiRoleHeaderBilaKosong() {
		login("pemutus.cabang", "PEMUTUS_CABANG");
		when(workflow.tugasUntuk("PEMUTUS_CABANG")).thenReturn(List.of(tugas(2, "PEMUTUS_CABANG")));

		assertThat(service.inbox(null)).singleElement().satisfies(t -> {
			assertThat(t.klaimId()).isEqualTo(7L);
			assertThat(t.nomorKlaim()).isEqualTo("KLM/JKT/2026/00001");
			assertThat(t.nilaiKlaim()).isEqualByComparingTo("180000000");
		});
	}
}
