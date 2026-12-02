package id.co.pgi.onekafalah.originasi.app;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import id.co.pgi.onekafalah.originasi.domain.pks.PksParams;
import id.co.pgi.onekafalah.originasi.domain.pks.PksParamsTest;
import id.co.pgi.onekafalah.originasi.infra.ijk.SertifikatIjkClient;
import id.co.pgi.onekafalah.originasi.infra.ijk.SertifikatIjkClient.HitungRequest;
import id.co.pgi.onekafalah.originasi.infra.ijk.SertifikatIjkClient.HitungResponse;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;

class PreviewPermohonanServiceTest {

	private final JsonMapper mapper = JsonMapper.builder().build();
	private final PksService pksService = mock();
	private final SertifikatIjkClient ijkClient = mock();
	private final PreviewPermohonanService service = new PreviewPermohonanService(pksService, ijkClient, mapper);

	private void pksAktif(Long id, String nomor, String paramsJson) {
		when(pksService.aktif(id)).thenReturn(new PksService.PksAktif(id, nomor, 10L, 1, LocalDate.of(2026, 1, 1),
				LocalDate.of(2026, 1, 1), LocalDate.of(2027, 12, 31), mapper.readTree(paramsJson)));
	}

	private static HitungResponse kasusA() {
		return new HitungResponse(new BigDecimal("225000000"), new BigDecimal("4836520"), new BigDecimal("10000"),
				new BigDecimal("50000"), new BigDecimal("4896520"),
				List.of(new HitungResponse.JadwalBulan(1, new BigDecimal("300000000"), new BigDecimal("375000"))));
	}

	@Test
	void kasusAMengirimParamsPksAktifDanMengembalikanHasilIjkDanJenis() {
		pksAktif(1L, "PKS-001", PksParamsTest.PKS_001);
		when(ijkClient.hitung(any())).thenReturn(kasusA());

		var hasil = service.preview(new PreviewPermohonanService.PreviewInput(1L, new BigDecimal("300000000"), 24,
				new BigDecimal("0.10")));

		ArgumentCaptor<HitungRequest> req = ArgumentCaptor.forClass(HitungRequest.class);
		verify(ijkClient).hitung(req.capture());
		assertThat(req.getValue().plafond()).isEqualByComparingTo("300000000");
		assertThat(req.getValue().tenorBulan()).isEqualTo(24);
		assertThat(req.getValue().marginPerTahun()).isEqualByComparingTo("0.10");
		HitungRequest.Params p = req.getValue().params();
		assertThat(p.coverage()).isEqualByComparingTo("0.75");
		assertThat(p.metodeIjk()).isEqualTo(PksParams.MetodeIjk.OUTSTANDING);
		assertThat(p.skemaAngsuran()).isEqualTo(PksParams.SkemaAngsuran.ANUITAS);
		assertThat(p.tarifIjkPerTahun()).isEqualByComparingTo("0.015");
		assertThat(p.biayaMeterai()).isEqualByComparingTo("10000");
		assertThat(p.biayaAdministrasi()).isEqualByComparingTo("50000");

		assertThat(hasil.ijk()).isEqualByComparingTo("4836520");
		assertThat(hasil.serviceCharge()).isEqualByComparingTo("4896520");
		assertThat(hasil.nilaiPenjaminan()).isEqualByComparingTo("225000000");
		assertThat(hasil.jenis()).isEqualTo("CAC");
		assertThat(hasil.pksVersi()).isEqualTo(1);
		assertThat(hasil.jadwal()).hasSize(1);
	}

	@Test
	void anuitasTanpaMarginDitolak400TanpaMemanggilEngine() {
		pksAktif(1L, "PKS-001", PksParamsTest.PKS_001);

		assertThatThrownBy(() -> service.preview(new PreviewPermohonanService.PreviewInput(1L,
				new BigDecimal("300000000"), 24, null)))
			.isInstanceOfSatisfying(ResponseStatusException.class,
					ex -> assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST))
			.hasMessageContaining("marginPerTahun");
		verifyNoInteractions(ijkClient);
	}

	@Test
	void metodePlafondTidakButuhMarginDanTidakMengirimSkema() {
		String pks002 = mapper.writeValueAsString(PksParams.gabung(mapper, PksParamsTest.PKS_001,
				Map.of("jenisPengajuan", List.of("CBC"), "batasPlafonCac", 0, "coverage", 1.0, "metodeIjk", "PLAFOND",
						"skemaAngsuran", "FLAT", "tarifIjkPerTahun", 0.012)));
		pksAktif(2L, "PKS-002", pks002);
		when(ijkClient.hitung(any())).thenReturn(kasusA());

		var hasil = service.preview(new PreviewPermohonanService.PreviewInput(2L, new BigDecimal("100000000"), 12,
				null));

		ArgumentCaptor<HitungRequest> req = ArgumentCaptor.forClass(HitungRequest.class);
		verify(ijkClient).hitung(req.capture());
		assertThat(req.getValue().marginPerTahun()).isNull();
		assertThat(req.getValue().params().metodeIjk()).isEqualTo(PksParams.MetodeIjk.PLAFOND);
		assertThat(req.getValue().params().skemaAngsuran()).isNull();
		assertThat(hasil.jenis()).isEqualTo("CBC");
	}
}
