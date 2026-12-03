package id.co.pgi.onekafalah.klaim.api;

import id.co.pgi.onekafalah.klaim.api.dto.KlaimRequest;
import id.co.pgi.onekafalah.klaim.api.dto.ValidasiKlaimView;
import id.co.pgi.onekafalah.klaim.app.ValidasiKlaimService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Klaim (docs/02 §3). */
@RestController
@RequestMapping("/api/klaim")
public class KlaimController {

	private final ValidasiKlaimService validasiService;

	public KlaimController(ValidasiKlaimService validasiService) {
		this.validasiService = validasiService;
	}

	/** Dry-run: checklist K01–K06 dan nilai disetujui, tidak menyimpan apa pun. */
	@PostMapping("/validasi")
	public ValidasiKlaimView validasi(@Valid @RequestBody KlaimRequest req) {
		return ValidasiKlaimView.dari(validasiService.validasi(req).keputusan());
	}
}
