package id.co.pgi.onekafalah.originasi.app;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import id.co.pgi.onekafalah.originasi.domain.konfigurasi.KonfigurasiDraft;
import id.co.pgi.onekafalah.originasi.domain.konfigurasi.TipeKonfigurasi;
import id.co.pgi.onekafalah.originasi.domain.matriks.LevelKewenangan;
import id.co.pgi.onekafalah.originasi.domain.matriks.MatriksKewenangan;
import id.co.pgi.onekafalah.originasi.domain.pks.StatusVersi;
import id.co.pgi.onekafalah.originasi.infra.persistence.AuditTrailRepository;
import id.co.pgi.onekafalah.originasi.infra.persistence.KonfigurasiDraftRepository;
import id.co.pgi.onekafalah.originasi.infra.persistence.MatriksKewenanganRepository;
import id.co.pgi.onekafalah.originasi.infra.security.CurrentUser;
import id.co.pgi.onekafalah.originasi.infra.security.UserContext;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import tools.jackson.databind.json.JsonMapper;

class MatriksServiceTest {

	private final JsonMapper mapper = JsonMapper.builder().build();
	private final MatriksKewenanganRepository repository = mock();
	private final KonfigurasiDraftRepository draftRepository = mock();
	private final AuditTrailRepository auditRepository = mock();
	private MatriksService service;

	private static MatriksKewenangan baris(int level, String jabatan, String nilaiMin) {
		return new MatriksKewenangan("PENJAMINAN", 1, level, jabatan, new BigDecimal(nilaiMin), StatusVersi.AKTIF);
	}

	@BeforeEach
	void setUp() {
		service = new MatriksService(repository, draftRepository,
				new AuditService(auditRepository, KonfigurasiServiceTest.CLOCK), mapper, KonfigurasiServiceTest.CLOCK);
		when(repository.findByProsesAndStatusOrderByLevel("PENJAMINAN", StatusVersi.AKTIF)).thenReturn(List.of(
				baris(1, "CHECKER_CABANG", "0"), baris(2, "KEPALA_CABANG", "0"),
				baris(3, "KEPALA_WILAYAH", "750000000"), baris(4, "DIREKSI", "2500000000")));
		when(repository.maxVersi("PENJAMINAN")).thenReturn(1);
		when(draftRepository.save(any())).thenAnswer(i -> i.getArgument(0));
		when(auditRepository.save(any())).thenAnswer(i -> i.getArgument(0));
		UserContext.set(new CurrentUser("admin.konfig", Set.of("ADMIN_KONFIGURASI")));
	}

	@AfterEach
	void clear() {
		UserContext.clear();
	}

	@Test
	void levelsMemakaiBarisAktif() {
		assertThat(service.levels("penjaminan", new BigDecimal("225000000")))
			.extracting(LevelKewenangan::jabatan).containsExactly("CHECKER_CABANG", "KEPALA_CABANG");
		assertThat(service.levels("PENJAMINAN", new BigDecimal("900000000")))
			.extracting(LevelKewenangan::jabatan).containsExactly("CHECKER_CABANG", "KEPALA_CABANG", "KEPALA_WILAYAH");
	}

	@Test
	void ubahAmbangKepalaWilayahLaluApproveMembuatVersiBaru() {
		DraftView draft = service.buatDraft("PENJAMINAN",
				List.of(new LevelKewenangan(3, "KEPALA_WILAYAH", new BigDecimal("150000000"))), "Demo ambang");

		assertThat(draft.tipe()).isEqualTo(TipeKonfigurasi.MATRIKS);
		assertThat(draft.payload().get("baris")).hasSize(4);
		assertThat(draft.payload().get("baris").get(2).get("nilaiMin").decimalValue()).isEqualByComparingTo("150000000");
		assertThat(draft.sebelum().get("baris").get(2).get("nilaiMin").decimalValue()).isEqualByComparingTo("750000000");

		var applier = new MatriksConfigApplier(repository, service, mapper);
		KonfigurasiDraft entity = KonfigurasiDraft.baru(TipeKonfigurasi.MATRIKS, "PENJAMINAN",
				mapper.writeValueAsString(draft.payload()), null, "admin.konfig", null,
				OffsetDateTime.now(KonfigurasiServiceTest.CLOCK));
		ConfigApplier.Hasil hasil = applier.terapkan(entity, "approver.konfig",
				OffsetDateTime.now(KonfigurasiServiceTest.CLOCK));

		InOrder urutan = inOrder(repository);
		urutan.verify(repository).nonaktifkan("PENJAMINAN");
		@SuppressWarnings("unchecked")
		ArgumentCaptor<List<MatriksKewenangan>> simpan = ArgumentCaptor.forClass(List.class);
		urutan.verify(repository).saveAll(simpan.capture());
		assertThat(simpan.getValue()).hasSize(4).allSatisfy(m -> {
			assertThat(m.getVersi()).isEqualTo(2);
			assertThat(m.getStatus()).isEqualTo(StatusVersi.AKTIF);
		});
		assertThat(simpan.getValue().get(2).getNilaiMin()).isEqualByComparingTo("150000000");
		assertThat(hasil.kode()).isEqualTo("PENJAMINAN");
		assertThat(hasil.versi()).isEqualTo(2);
		assertThat(mapper.readTree(hasil.sebelumJson()).get("versi").asInt()).isEqualTo(1);
	}
}
