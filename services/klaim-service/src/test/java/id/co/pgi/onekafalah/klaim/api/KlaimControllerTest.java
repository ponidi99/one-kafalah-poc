package id.co.pgi.onekafalah.klaim.api;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import id.co.pgi.onekafalah.klaim.api.dto.KlaimView;
import id.co.pgi.onekafalah.klaim.app.KlaimService;
import id.co.pgi.onekafalah.klaim.app.ValidasiKlaimService;
import id.co.pgi.onekafalah.klaim.domain.klaim.HasilRule;
import id.co.pgi.onekafalah.klaim.domain.klaim.StatusKlaim;
import java.time.LocalDate;
import java.util.List;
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
	private final KlaimService klaim = mock();
	private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new KlaimController(validasi, klaim))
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

	@Test
	void submit201DenganFieldDocs02() throws Exception {
		when(klaim.ajukan(any())).thenReturn(new KlaimView(7L, "KLM/JKT/2026/00001", "SK/JKT/202411/000101",
				StatusKlaim.MENUNGGU_PERSETUJUAN, 3, 95, LocalDate.parse("2026-12-03"), new BigDecimal("240000000"),
				new BigDecimal("180000000"), new BigDecimal("180000000"), null,
				List.of(new HasilRule("K01", true, "ok")), List.of(), "maker.jkt", null));

		mvc.perform(post("/api/klaim").contentType(MediaType.APPLICATION_JSON).content(BODY))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.id").value(7))
			.andExpect(jsonPath("$.nomor").value("KLM/JKT/2026/00001"))
			.andExpect(jsonPath("$.status").value("MENUNGGU_PERSETUJUAN"))
			.andExpect(jsonPath("$.nilaiDisetujui").value(180000000))
			.andExpect(jsonPath("$.nomorSk").isEmpty())
			.andExpect(jsonPath("$.checklist[0].kode").value("K01"));
	}

	@Test
	void skPdfInline() throws Exception {
		when(klaim.skPdf(7L)).thenReturn(new KlaimService.PdfSk("SKK/JKT/2026/00001", "%PDF-1.4".getBytes()));

		mvc.perform(get("/api/klaim/7/sk-pdf"))
			.andExpect(status().isOk())
			.andExpect(content().contentType(MediaType.APPLICATION_PDF))
			.andExpect(header().string("Content-Disposition", "inline; filename=\"SK-Klaim-SKK-JKT-2026-00001.pdf\""));
	}
}
