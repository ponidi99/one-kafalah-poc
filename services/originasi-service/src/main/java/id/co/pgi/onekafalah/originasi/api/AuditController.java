package id.co.pgi.onekafalah.originasi.api;

import id.co.pgi.onekafalah.originasi.app.AuditQueryService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Audit trail (docs/02 §1 "Lain-lain"): array terbaru dulu; total baris di header X-Total-Count. */
@RestController
@Validated
public class AuditController {

	static final String TOTAL = "X-Total-Count";

	private final AuditQueryService service;

	public AuditController(AuditQueryService service) {
		this.service = service;
	}

	@GetMapping("/api/audit")
	public ResponseEntity<List<AuditQueryService.AuditView>> audit(@RequestParam(required = false) String entitas,
			@RequestParam(required = false) String entitasId, @RequestParam(required = false) String aksi,
			@RequestParam(required = false) String user, @RequestParam(defaultValue = "0") @Min(0) int page,
			@RequestParam(defaultValue = "50") @Min(1) @Max(200) int size) {
		Page<AuditQueryService.AuditView> hasil = service.cari(new AuditQueryService.Filter(entitas, entitasId, aksi,
				user), page, size);
		return ResponseEntity.ok().header(TOTAL, String.valueOf(hasil.getTotalElements())).body(hasil.getContent());
	}
}
