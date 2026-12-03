package id.co.pgi.onekafalah.klaim.api;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import id.co.pgi.onekafalah.klaim.app.ValidasiKlaimService;
import id.co.pgi.onekafalah.klaim.app.ValidasiKlaimService.HasilValidasi;
import id.co.pgi.onekafalah.klaim.domain.klaim.KeputusanKlaim;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class KlaimControllerTest {

	static final String BODY = """
			{ "nomorSertifikat": "SK/JKT/202411/000101", "kolektibilitas": 3, "hariTunggakan": 95,
			  "tanggalWanprestasi": "2026-12-03", "outstandingPokok": 240000000, "nilaiDiajukan": 180000000 }""";

	private final ValidasiKlaimService validasi = mock();
	private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new KlaimController(validasi))
		.setControllerAdvice(new ProblemDetailsHandler())
		.build();

	@Test
	void validasiMengembalikanChecklistDanNilai() throws Exception {
		KeputusanKlaim k = new KeputusanKlaim();
		for (String kode : new String[] { "K01", "K02", "K03", "K04", "K05", "K06" }) {
			k.tambah(kode, true, "ok");
		}
		k.setNilaiDisetujui(new BigDecimal("180000000"));
		when(validasi.validasi(any())).thenReturn(new HasilValidasi(null, k));

		mvc.perform(post("/api/klaim/validasi").contentType(MediaType.APPLICATION_JSON).content(BODY))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.lulus").value(true))
			.andExpect(jsonPath("$.nilaiDisetujui").value(180000000))
			.andExpect(jsonPath("$.checklist", hasSize(6)))
			.andExpect(jsonPath("$.checklist[0].kode").value("K01"))
			.andExpect(jsonPath("$.checklist[0].pesan").value("ok"));
	}

	@Test
	void bodyTidakValid400() throws Exception {
		mvc.perform(post("/api/klaim/validasi").contentType(MediaType.APPLICATION_JSON)
			.content(BODY.replace("\"kolektibilitas\": 3", "\"kolektibilitas\": 9")))
			.andExpect(status().isBadRequest());
	}
}
