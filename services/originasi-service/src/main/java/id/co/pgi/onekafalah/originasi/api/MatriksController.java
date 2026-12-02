package id.co.pgi.onekafalah.originasi.api;

import id.co.pgi.onekafalah.originasi.app.DraftView;
import id.co.pgi.onekafalah.originasi.app.MatriksService;
import id.co.pgi.onekafalah.originasi.domain.matriks.LevelKewenangan;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Konfigurasi – Matriks kewenangan (docs/02 §1). */
@RestController
@RequestMapping("/api/matriks")
public class MatriksController {

	private final MatriksService service;

	public MatriksController(MatriksService service) {
		this.service = service;
	}

	public record Baris(@NotNull @Positive Integer level, @NotBlank String jabatan,
			@NotNull @PositiveOrZero BigDecimal nilaiMin) {
	}

	/** {@code baris} digabung per level di atas matriks aktif proses tersebut. */
	public record DraftMatriksRequest(@NotBlank String proses, @NotEmpty List<@Valid Baris> baris,
			@Size(max = 500) String catatan) {
	}

	@GetMapping
	public List<MatriksService.BarisView> aktif(@RequestParam String proses) {
		return service.aktif(proses);
	}

	@GetMapping("/levels")
	public List<LevelKewenangan> levels(@RequestParam String proses, @RequestParam BigDecimal nilai) {
		return service.levels(proses, nilai);
	}

	@PostMapping("/draft")
	@ResponseStatus(HttpStatus.CREATED)
	public DraftView buatDraft(@Valid @RequestBody DraftMatriksRequest request) {
		return service.buatDraft(request.proses(),
				request.baris().stream().map(b -> new LevelKewenangan(b.level(), b.jabatan(), b.nilaiMin())).toList(),
				request.catatan());
	}
}
