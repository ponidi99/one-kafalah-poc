package id.co.pgi.onekafalah.originasi.api;

import id.co.pgi.onekafalah.originasi.app.DraftView;
import id.co.pgi.onekafalah.originasi.app.PksService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Konfigurasi – PKS (docs/02 §1). */
@RestController
@RequestMapping("/api/pks")
public class PksController {

	private final PksService service;

	public PksController(PksService service) {
		this.service = service;
	}

	/** {@code params} boleh sebagian: digabung di atas params versi aktif. */
	public record DraftPksRequest(@NotEmpty Map<String, Object> params, @NotNull LocalDate berlakuMulai,
			@Size(max = 500) String catatan) {
	}

	@GetMapping
	public List<PksService.PksRingkas> daftar() {
		return service.daftar();
	}

	@GetMapping("/{pksId}")
	public PksService.PksDetail detail(@PathVariable Long pksId) {
		return service.detail(pksId);
	}

	@GetMapping("/{pksId}/aktif")
	public PksService.PksAktif aktif(@PathVariable Long pksId) {
		return service.aktif(pksId);
	}

	@PostMapping("/{pksId}/draft")
	@ResponseStatus(HttpStatus.CREATED)
	public DraftView buatDraft(@PathVariable Long pksId, @Valid @RequestBody DraftPksRequest request) {
		return service.buatDraft(pksId, request.params(), request.berlakuMulai(), request.catatan());
	}
}
