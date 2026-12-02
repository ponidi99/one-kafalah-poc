package id.co.pgi.onekafalah.originasi.api;

import id.co.pgi.onekafalah.originasi.app.PreviewPermohonanService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import java.math.BigDecimal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Penjaminan (docs/02 §1). */
@RestController
@RequestMapping("/api/permohonan")
public class PermohonanController {

	private final PreviewPermohonanService previewService;

	public PermohonanController(PreviewPermohonanService previewService) {
		this.previewService = previewService;
	}

	/** Body = request permohonan; field selain di bawah (nik, nama, ...) diabaikan oleh preview. */
	public record PreviewRequest(@NotNull Long pksId, @NotNull @Positive BigDecimal plafond,
			@NotNull @Min(1) @Max(600) Integer tenorBulan, @PositiveOrZero @DecimalMax("1") BigDecimal marginPerTahun) {
	}

	/** Hitung IJK tanpa menyimpan. */
	@PostMapping("/preview")
	public PreviewPermohonanService.PreviewHasil preview(@Valid @RequestBody PreviewRequest request) {
		return previewService.preview(new PreviewPermohonanService.PreviewInput(request.pksId(), request.plafond(),
				request.tenorBulan(), request.marginPerTahun()));
	}
}
