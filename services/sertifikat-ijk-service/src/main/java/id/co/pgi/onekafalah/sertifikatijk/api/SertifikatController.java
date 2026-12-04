package id.co.pgi.onekafalah.sertifikatijk.api;

import id.co.pgi.onekafalah.sertifikatijk.api.dto.SertifikatView;
import id.co.pgi.onekafalah.sertifikatijk.app.SertifikatService;
import id.co.pgi.onekafalah.sertifikatijk.app.SertifikatService.PdfSertifikat;
import java.util.List;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.json.JsonMapper;

/**
 * Sertifikat Kafalah (docs/02 §2). Nomor (berisi '/') hanya lewat query {@code ?nomor=}; path hanya menerima id
 * numerik.
 */
@RestController
@RequestMapping("/api/sertifikat")
public class SertifikatController {

	private final SertifikatService service;
	private final JsonMapper mapper;

	public SertifikatController(SertifikatService service, JsonMapper mapper) {
		this.service = service;
		this.mapper = mapper;
	}

	@GetMapping
	public List<SertifikatView> daftar(@RequestParam(required = false) String nik) {
		return service.daftar(nik).stream().map(s -> SertifikatView.dari(s, mapper)).toList();
	}

	@GetMapping("/detail")
	public SertifikatView detailNomor(@RequestParam String nomor) {
		return SertifikatView.dari(service.detail(nomor), mapper);
	}

	@GetMapping("/{id:\\d+}")
	public SertifikatView detailId(@PathVariable Long id) {
		return SertifikatView.dari(service.detail(id), mapper);
	}

	@GetMapping("/pdf")
	public ResponseEntity<byte[]> pdfNomor(@RequestParam String nomor) {
		return pdf(service.pdf(service.detail(nomor)));
	}

	@GetMapping("/{id:\\d+}/pdf")
	public ResponseEntity<byte[]> pdfId(@PathVariable Long id) {
		return pdf(service.pdf(service.detail(id)));
	}

	private static ResponseEntity<byte[]> pdf(PdfSertifikat pdf) {
		return ResponseEntity.ok()
			.contentType(MediaType.APPLICATION_PDF)
			.header(HttpHeaders.CONTENT_DISPOSITION,
					ContentDisposition.inline().filename(pdf.namaFile()).build().toString())
			.body(pdf.isi());
	}
}
