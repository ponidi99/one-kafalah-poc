package id.co.pgi.onekafalah.sertifikatijk.api;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import id.co.pgi.onekafalah.sertifikatijk.infra.web.CorrelationIdFilter;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** MockMvc standalone: tanpa Spring context, DB, maupun Kafka. */
class ProblemDetailsHandlerTest {

	record Body(@NotBlank String nama) {
	}

	@RestController
	static class TestController {

		@PostMapping("/t/valid")
		String valid(@Valid @RequestBody Body body) {
			return "ok";
		}

		@GetMapping("/t/404")
		String notFound() {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Permohonan tidak ditemukan");
		}

		@GetMapping("/t/conflict")
		String conflict() {
			throw new DataIntegrityViolationException("duplicate key value violates unique constraint");
		}

		@GetMapping("/t/boom")
		String boom() {
			throw new IllegalStateException("rahasia internal");
		}
	}

	private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new TestController())
		.setControllerAdvice(new ProblemDetailsHandler())
		.addFilters(new CorrelationIdFilter())
		.build();

	@Test
	void validasiGagalMenjadiProblem400DenganDaftarField() throws Exception {
		mvc.perform(post("/t/valid").contentType(MediaType.APPLICATION_JSON).content("{\"nama\":\"\"}")
				.header(CorrelationIdFilter.HEADER, "cid-1"))
			.andExpect(status().isBadRequest())
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.status").value(400))
			.andExpect(jsonPath("$.title").value("Validasi gagal"))
			.andExpect(jsonPath("$.errors[0].field").value("nama"))
			.andExpect(jsonPath("$.correlationId").value("cid-1"))
			.andExpect(jsonPath("$.timestamp").exists());
	}

	@Test
	void responseStatusExceptionMenjadiProblem() throws Exception {
		mvc.perform(get("/t/404"))
			.andExpect(status().isNotFound())
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.detail").value("Permohonan tidak ditemukan"))
			.andExpect(jsonPath("$.correlationId").exists());
	}

	@Test
	void konflikDataMenjadi409() throws Exception {
		mvc.perform(get("/t/conflict"))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.title").value("Konflik data"))
			.andExpect(jsonPath("$.detail", not(containsString("duplicate key"))));
	}

	@Test
	void errorTakTerdugaTidakMembocorkanPesanInternal() throws Exception {
		mvc.perform(get("/t/boom").header(CorrelationIdFilter.HEADER, "cid-500"))
			.andExpect(status().isInternalServerError())
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(header().string(CorrelationIdFilter.HEADER, "cid-500"))
			.andExpect(jsonPath("$.correlationId").value("cid-500"))
			.andExpect(jsonPath("$.detail", not(containsString("rahasia"))));
	}
}
