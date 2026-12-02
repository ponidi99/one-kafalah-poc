package id.co.pgi.onekafalah.originasi.api;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import id.co.pgi.onekafalah.originasi.app.DraftView;
import id.co.pgi.onekafalah.originasi.app.KonfigurasiService;
import id.co.pgi.onekafalah.originasi.app.MatriksService;
import id.co.pgi.onekafalah.originasi.app.PksService;
import id.co.pgi.onekafalah.originasi.domain.konfigurasi.StatusDraft;
import id.co.pgi.onekafalah.originasi.domain.konfigurasi.TipeKonfigurasi;
import id.co.pgi.onekafalah.originasi.domain.matriks.LevelKewenangan;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;

/** Rute dan pemetaan error konfigurasi (MockMvc standalone, service di-mock). */
class KonfigurasiControllerTest {

	private final KonfigurasiService konfigurasi = mock();
	private final PksService pks = mock();
	private final MatriksService matriks = mock();
	private final MockMvc mvc = MockMvcBuilders
		.standaloneSetup(new KonfigurasiController(konfigurasi), new PksController(pks), new MatriksController(matriks))
		.setControllerAdvice(new ProblemDetailsHandler())
		.build();

	private static DraftView draft(StatusDraft status) {
		return new DraftView(7L, TipeKonfigurasi.PKS, "1", status, null, null, null, "admin.konfig", null,
				"approver.konfig", null, null);
	}

	@Test
	void approveMengembalikanDraftDisetujui() throws Exception {
		when(konfigurasi.approve(7L)).thenReturn(draft(StatusDraft.DISETUJUI));
		mvc.perform(post("/api/konfigurasi/draft/7/approve"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("DISETUJUI"))
			.andExpect(jsonPath("$.tipe").value("PKS"));
	}

	@Test
	void makerCheckerMenjadiProblem403() throws Exception {
		when(konfigurasi.approve(7L))
			.thenThrow(new ResponseStatusException(HttpStatus.FORBIDDEN, "Maker-checker: draft tidak boleh diputus oleh pembuatnya."));
		mvc.perform(post("/api/konfigurasi/draft/7/approve"))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.detail").value("Maker-checker: draft tidak boleh diputus oleh pembuatnya."));
	}

	@Test
	void rejectTanpaBodyDiterima() throws Exception {
		when(konfigurasi.reject(7L, null)).thenReturn(draft(StatusDraft.DITOLAK));
		mvc.perform(post("/api/konfigurasi/draft/7/reject")).andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("DITOLAK"));
	}

	@Test
	void draftPksTanpaBerlakuMulaiDitolak400() throws Exception {
		mvc.perform(post("/api/pks/1/draft").contentType(MediaType.APPLICATION_JSON)
				.content("{\"params\":{\"tarifIjkPerTahun\":0.0125}}"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[0].field").value("berlakuMulai"));
		verifyNoInteractions(pks);
	}

	@Test
	void draftPksDiteruskanKeService() throws Exception {
		when(pks.buatDraft(eq(1L), any(), any(), any())).thenReturn(draft(StatusDraft.DRAFT));
		mvc.perform(post("/api/pks/1/draft").contentType(MediaType.APPLICATION_JSON)
				.content("{\"params\":{\"tarifIjkPerTahun\":0.0125},\"berlakuMulai\":\"2026-12-08\",\"catatan\":\"x\"}"))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.id").value(7));
	}

	@Test
	void levelsMengembalikanDaftarJabatan() throws Exception {
		when(matriks.levels("PENJAMINAN", new BigDecimal("225000000"))).thenReturn(List.of(
				new LevelKewenangan(1, "CHECKER_CABANG", BigDecimal.ZERO),
				new LevelKewenangan(2, "KEPALA_CABANG", BigDecimal.ZERO)));
		mvc.perform(get("/api/matriks/levels").param("proses", "PENJAMINAN").param("nilai", "225000000"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$[0].jabatan").value("CHECKER_CABANG"))
			.andExpect(jsonPath("$[1].level").value(2));
	}
}
