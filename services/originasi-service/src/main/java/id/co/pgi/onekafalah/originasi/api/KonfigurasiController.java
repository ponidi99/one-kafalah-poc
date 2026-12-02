package id.co.pgi.onekafalah.originasi.api;

import id.co.pgi.onekafalah.originasi.app.DraftView;
import id.co.pgi.onekafalah.originasi.app.KonfigurasiService;
import id.co.pgi.onekafalah.originasi.domain.konfigurasi.StatusDraft;
import id.co.pgi.onekafalah.originasi.domain.konfigurasi.TipeKonfigurasi;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Maker-checker generik draft konfigurasi (PKS / MATRIKS / KONEKSI), docs/02 §1. */
@RestController
@RequestMapping("/api/konfigurasi/draft")
public class KonfigurasiController {

	private final KonfigurasiService service;

	public KonfigurasiController(KonfigurasiService service) {
		this.service = service;
	}

	public record RejectRequest(@Size(max = 500) String catatan) {
	}

	@GetMapping
	public List<DraftView> daftar(@RequestParam(required = false) StatusDraft status,
			@RequestParam(required = false) TipeKonfigurasi tipe) {
		return service.daftar(status, tipe);
	}

	@GetMapping("/{draftId}")
	public DraftView detail(@PathVariable Long draftId) {
		return service.detail(draftId);
	}

	@PostMapping("/{draftId}/submit")
	public DraftView submit(@PathVariable Long draftId) {
		return service.submit(draftId);
	}

	@PostMapping("/{draftId}/approve")
	public DraftView approve(@PathVariable Long draftId) {
		return service.approve(draftId);
	}

	@PostMapping("/{draftId}/reject")
	public DraftView reject(@PathVariable Long draftId, @Valid @RequestBody(required = false) RejectRequest request) {
		return service.reject(draftId, request == null ? null : request.catatan());
	}
}
