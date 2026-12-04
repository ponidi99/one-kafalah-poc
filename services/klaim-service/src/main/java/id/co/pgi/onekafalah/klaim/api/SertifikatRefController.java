package id.co.pgi.onekafalah.klaim.api;

import id.co.pgi.onekafalah.klaim.api.dto.SertifikatRefView;
import id.co.pgi.onekafalah.klaim.app.SertifikatRefService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.json.JsonMapper;

/** Cache sertifikat dari event (docs/02 §3). Nomor (berisi '/') hanya lewat query. */
@RestController
public class SertifikatRefController {

	private final SertifikatRefService service;
	private final JsonMapper mapper;

	public SertifikatRefController(SertifikatRefService service, JsonMapper mapper) {
		this.service = service;
		this.mapper = mapper;
	}

	@GetMapping("/api/sertifikat-ref")
	public List<SertifikatRefView> cari(@RequestParam(required = false) String nik,
			@RequestParam(required = false) String nomor) {
		return service.cari(nik, nomor).stream().map(s -> SertifikatRefView.dari(s, mapper)).toList();
	}
}
