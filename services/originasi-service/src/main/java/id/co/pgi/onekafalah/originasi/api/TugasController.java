package id.co.pgi.onekafalah.originasi.api;

import id.co.pgi.onekafalah.originasi.app.TugasService;
import id.co.pgi.onekafalah.originasi.domain.persetujuan.Keputusan;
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

/** Inbox tugas persetujuan penjaminan (docs/02 §1). */
@RestController
@RequestMapping("/api/tugas")
public class TugasController {

	private final TugasService tugasService;

	public TugasController(TugasService tugasService) {
		this.tugasService = tugasService;
	}

	public record SelesaiRequest(@NotNull Keputusan keputusan, @Size(max = 500) String catatan) {
	}

	@GetMapping
	public List<TugasService.TugasView> inbox(@RequestParam(required = false) String role) {
		return tugasService.inbox(role);
	}

	@PostMapping("/{taskId}/selesai")
	public TugasService.SelesaiView selesai(@PathVariable String taskId, @Valid @RequestBody SelesaiRequest request) {
		return tugasService.selesai(taskId, request.keputusan(), request.catatan());
	}
}
