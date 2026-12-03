package id.co.pgi.onekafalah.sertifikatijk.api;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import id.co.pgi.onekafalah.sertifikatijk.app.SertifikatService;
import id.co.pgi.onekafalah.sertifikatijk.app.SertifikatService.PdfSertifikat;
import id.co.pgi.onekafalah.sertifikatijk.domain.sertifikat.Sertifikat;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;

/** Nomor sertifikat berisi '/': hanya lewat {@code ?nomor=}; path hanya id numerik. MockMvc standalone. */
class SertifikatControllerTest {

	private static final String NOMOR = "SK/JKT/202612/000001";

	private final SertifikatService service = mock(SertifikatService.class);
	private final MockMvc mvc = MockMvcBuilders
		.standaloneSetup(new SertifikatController(service, JsonMapper.builder().findAndAddModules().build()))
		.setControllerAdvice(new ProblemDetailsHandler())
		.build();

	private static Sertifikat contoh() {
		return new Sertifikat(NOMOR, 7L, 12L, "PRM/JKT/2026/000012", 1L, 1, "PKS-001", "Bank Syariah Nusantara (dummy)",
				"JKT", "BARU", new Sertifikat.Terjamin("3273011505850001", "Ahmad Fauzi", "CIF-A-20261208-0012"),
				new BigDecimal("300000000.00"), new BigDecimal("0.7500"), new BigDecimal("225000000.00"), 24,
				LocalDate.of(2026, 12, 8), LocalDate.of(2028, 12, 8), new BigDecimal("4836520.00"),
				"{\"minKolektibilitasKlaim\":3}", OffsetDateTime.parse("2026-12-08T09:35:00+07:00"));
	}

	@Test
	void daftarDenganFilterNik() throws Exception {
		when(service.daftar("3273011505850001")).thenReturn(List.of(contoh()));

		mvc.perform(get("/api/sertifikat").param("nik", "3273011505850001"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$[0].nomor").value(NOMOR))
			.andExpect(jsonPath("$[0].nama").value("Ahmad Fauzi"))
			.andExpect(jsonPath("$[0].namaMitra").value("Bank Syariah Nusantara (dummy)"))
			.andExpect(jsonPath("$[0].statusIjk").value("LUNAS"))
			.andExpect(jsonPath("$[0].klaimParams.minKolektibilitasKlaim").value(3));
	}

	@Test
	void detailLewatQueryNomorBerisiGaringMiring() throws Exception {
		when(service.detail(NOMOR)).thenReturn(contoh());

		mvc.perform(get("/api/sertifikat/detail").param("nomor", NOMOR))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.nomor").value(NOMOR))
			.andExpect(jsonPath("$.nilaiPenjaminan").value(225000000.00));
	}

	@Test
	void detailLewatIdNumerik() throws Exception {
		when(service.detail(7L)).thenReturn(contoh());

		mvc.perform(get("/api/sertifikat/7")).andExpect(status().isOk()).andExpect(jsonPath("$.nomor").value(NOMOR));
	}

	@Test
	void nomorTidakAda404() throws Exception {
		when(service.detail("SK/X/1"))
			.thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "Sertifikat SK/X/1 tidak ditemukan."));

		mvc.perform(get("/api/sertifikat/detail").param("nomor", "SK/X/1")).andExpect(status().isNotFound());
	}

	@Test
	void pdfLewatQueryNomorDanId() throws Exception {
		byte[] isi = "%PDF-1.4 dummy".getBytes(StandardCharsets.ISO_8859_1);
		when(service.detail(NOMOR)).thenReturn(contoh());
		when(service.detail(7L)).thenReturn(contoh());
		when(service.pdf(any())).thenReturn(new PdfSertifikat(NOMOR, isi));

		mvc.perform(get("/api/sertifikat/pdf").param("nomor", NOMOR))
			.andExpect(status().isOk())
			.andExpect(content().contentType(MediaType.APPLICATION_PDF))
			.andExpect(header().string("Content-Disposition",
					"inline; filename=\"Sertifikat-SK-JKT-202612-000001.pdf\""))
			.andExpect(content().bytes(isi));
		mvc.perform(get("/api/sertifikat/7/pdf"))
			.andExpect(status().isOk())
			.andExpect(content().contentType(MediaType.APPLICATION_PDF));
	}
}
