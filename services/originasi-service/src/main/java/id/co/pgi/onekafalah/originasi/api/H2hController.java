package id.co.pgi.onekafalah.originasi.api;

import id.co.pgi.onekafalah.originasi.app.PermohonanService;
import id.co.pgi.onekafalah.originasi.domain.pks.Mitra;
import id.co.pgi.onekafalah.originasi.infra.persistence.MitraRepository;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** Kanal H2H mitra (docs/02 §1): autentikasi POC dengan {@code X-API-Key} = {@code mitra.api_key}. */
@RestController
@RequestMapping("/api/h2h/v1")
public class H2hController {

	private final PermohonanService permohonanService;
	private final MitraRepository mitraRepository;

	public H2hController(PermohonanService permohonanService, MitraRepository mitraRepository) {
		this.permohonanService = permohonanService;
		this.mitraRepository = mitraRepository;
	}

	@PostMapping("/permohonan")
	@ResponseStatus(HttpStatus.CREATED)
	public PermohonanService.PermohonanView submit(@RequestHeader(name = "X-API-Key", required = false) String apiKey,
			@Valid @RequestBody PermohonanController.PermohonanRequest request) {
		Mitra mitra = apiKey == null || apiKey.isBlank() ? null
				: mitraRepository.findByApiKeyAndAktifTrue(apiKey.trim()).orElse(null);
		if (mitra == null) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "X-API-Key tidak valid.");
		}
		return permohonanService.submitH2h(request.input(), mitra);
	}
}
