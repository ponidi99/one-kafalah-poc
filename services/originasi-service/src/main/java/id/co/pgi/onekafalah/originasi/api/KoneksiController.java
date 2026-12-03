package id.co.pgi.onekafalah.originasi.api;

import id.co.pgi.onekafalah.originasi.app.DraftView;
import id.co.pgi.onekafalah.originasi.app.KoneksiService;
import id.co.pgi.onekafalah.originasi.domain.koneksi.HasilUji;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Konfigurasi – Connection Registry (docs/02 §1). Submit/approve/reject lewat /api/konfigurasi/draft. */
@RestController
@RequestMapping("/api/koneksi")
public class KoneksiController {

	private final KoneksiService service;

	public KoneksiController(KoneksiService service) {
		this.service = service;
	}

	public record DraftKoneksiRequest(@Size(max = 300) String url, @Size(max = 80) String username,
			@Size(max = 80) String secretRef, Integer timeoutMs, Integer retry, @Size(max = 500) String catatan) {
	}

	@GetMapping
	public List<KoneksiService.KoneksiView> daftar() {
		return service.daftar();
	}

	@GetMapping("/{kode}/aktif")
	public KoneksiService.AktifView aktif(@PathVariable String kode) {
		return service.aktif(kode);
	}

	@PostMapping("/{kode}/draft")
	@ResponseStatus(HttpStatus.CREATED)
	public DraftView buatDraft(@PathVariable String kode, @Valid @RequestBody DraftKoneksiRequest r) {
		return service.buatDraft(kode,
				new KoneksiService.DraftRequest(r.url(), r.username(), r.secretRef(), r.timeoutMs(), r.retry(),
						r.catatan()));
	}

	@PostMapping("/draft/{draftId}/test")
	public HasilUji test(@PathVariable Long draftId) {
		return service.uji(draftId);
	}
}
