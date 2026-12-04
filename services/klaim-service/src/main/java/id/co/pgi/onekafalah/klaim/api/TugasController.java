package id.co.pgi.onekafalah.klaim.api;

import id.co.pgi.onekafalah.klaim.app.TugasKlaimService;
import id.co.pgi.onekafalah.klaim.domain.persetujuan.Keputusan;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Inbox persetujuan klaim (docs/02 §3). */
@RestController
@RequestMapping("/api/tugas")
public class TugasController {

	private final TugasKlaimService service;

	public TugasController(TugasKlaimService service) {
		this.service = service;
	}

	public record SelesaiRequest(@NotNull Keputusan keputusan, @Size(max = 500) String catatan) {
	}

	@GetMapping
	public List<TugasKlaimService.TugasView> inbox(@RequestParam(required = false) String role) {
		return service.inbox(role);
	}

	@PostMapping("/{taskId}/selesai")
	public TugasKlaimService.SelesaiView selesai(@PathVariable String taskId, @Valid @RequestBody SelesaiRequest req) {
		return service.selesai(taskId, req.keputusan(), req.catatan());
	}
}
