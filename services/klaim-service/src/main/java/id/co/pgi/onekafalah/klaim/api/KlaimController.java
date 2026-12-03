package id.co.pgi.onekafalah.klaim.api;

import id.co.pgi.onekafalah.klaim.api.dto.KlaimRequest;
import id.co.pgi.onekafalah.klaim.api.dto.KlaimView;
import id.co.pgi.onekafalah.klaim.api.dto.ValidasiKlaimView;
import id.co.pgi.onekafalah.klaim.app.KlaimService;
import id.co.pgi.onekafalah.klaim.app.ValidasiKlaimService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Klaim (docs/02 §3). */
@RestController
@RequestMapping("/api/klaim")
public class KlaimController {

	private final ValidasiKlaimService validasiService;
	private final KlaimService klaimService;

	public KlaimController(ValidasiKlaimService validasiService, KlaimService klaimService) {
		this.validasiService = validasiService;
		this.klaimService = klaimService;
	}

	/** Dry-run: checklist K01–K06 dan nilai disetujui, tidak menyimpan apa pun. */
	@PostMapping("/validasi")
	public ValidasiKlaimView validasi(@Valid @RequestBody KlaimRequest req) {
		return ValidasiKlaimView.dari(validasiService.validasi(req).keputusan());
	}

	/** Submit: lulus → MENUNGGU_PERSETUJUAN + proses Flowable; gagal → DITOLAK_SISTEM. */
	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public KlaimView ajukan(@Valid @RequestBody KlaimRequest req) {
		return klaimService.ajukan(req);
	}

	@GetMapping
	public List<KlaimView> daftar() {
		return klaimService.daftar();
	}

	@GetMapping("/{id:\\d+}")
	public KlaimView detail(@PathVariable Long id) {
		return klaimService.detail(id);
	}

	@GetMapping("/{id:\\d+}/sk-pdf")
	public ResponseEntity<byte[]> skPdf(@PathVariable Long id) {
		KlaimService.PdfSk pdf = klaimService.skPdf(id);
		return ResponseEntity.ok()
			.contentType(MediaType.APPLICATION_PDF)
			.header(HttpHeaders.CONTENT_DISPOSITION,
					ContentDisposition.inline().filename(pdf.namaFile()).build().toString())
			.body(pdf.isi());
	}
}
