package id.co.pgi.onekafalah.sertifikatijk.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

/** MockMvc standalone: tanpa Spring context, DB, maupun Kafka. */
class IjkControllerTest {

	private final MockMvc mvc;

	IjkControllerTest() {
		LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
		validator.afterPropertiesSet();
		mvc = MockMvcBuilders.standaloneSetup(new IjkController())
			.setControllerAdvice(new ProblemDetailsHandler())
			.setValidator(validator)
			.build();
	}

	private static String body(String metode, String skema) {
		return """
				{ "plafond": 300000000, "tenorBulan": 24, "marginPerTahun": 0.10,
				  "params": { "coverage": 0.75, %s %s "tarifIjkPerTahun": 0.015,
				              "biayaMeterai": 10000, "biayaAdministrasi": 50000 } }
				""".formatted(metode == null ? "" : "\"metodeIjk\": \"" + metode + "\",",
				skema == null ? "" : "\"skemaAngsuran\": \"" + skema + "\",");
	}

	@Test
	void contohKontrakDocs02() throws Exception {
		mvc.perform(post("/api/ijk/hitung").contentType(MediaType.APPLICATION_JSON).content(body("OUTSTANDING", "ANUITAS")))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.nilaiPenjaminan").value(225000000))
			.andExpect(jsonPath("$.ijk").value(4836520))
			.andExpect(jsonPath("$.biayaMeterai").value(10000))
			.andExpect(jsonPath("$.biayaAdministrasi").value(50000))
			.andExpect(jsonPath("$.serviceCharge").value(4896520))
			.andExpect(jsonPath("$.jadwal.length()").value(24))
			.andExpect(jsonPath("$.jadwal[0].bulan").value(1))
			.andExpect(jsonPath("$.jadwal[0].outstandingAwal").value(300000000))
			.andExpect(jsonPath("$.jadwal[0].ijkBulan").value(375000));
	}

	@Test
	void metodeKosongDitolak400() throws Exception {
		mvc.perform(post("/api/ijk/hitung").contentType(MediaType.APPLICATION_JSON).content(body(null, "FLAT")))
			.andExpect(status().isBadRequest())
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.errors[0].field").value("params.metodeIjk"));
	}

	@Test
	void outstandingTanpaSkemaDitolak400() throws Exception {
		mvc.perform(post("/api/ijk/hitung").contentType(MediaType.APPLICATION_JSON).content(body("OUTSTANDING", null)))
			.andExpect(status().isBadRequest())
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
	}
}
