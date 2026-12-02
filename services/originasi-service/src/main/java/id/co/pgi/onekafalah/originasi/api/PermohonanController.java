package id.co.pgi.onekafalah.originasi.api;

import id.co.pgi.onekafalah.originasi.app.PermohonanService;
import id.co.pgi.onekafalah.originasi.app.PreviewPermohonanService;
import id.co.pgi.onekafalah.originasi.domain.permohonan.AsalData;
import id.co.pgi.onekafalah.originasi.domain.permohonan.StatusPermohonan;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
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
	private final PermohonanService permohonanService;

	public PermohonanController(PreviewPermohonanService previewService, PermohonanService permohonanService) {
		this.previewService = previewService;
		this.permohonanService = permohonanService;
	}

	/** Request permohonan (docs/02 §1), dipakai web dan H2H. */
	public record PermohonanRequest(@NotNull Long pksId, @NotBlank @Pattern(regexp = "\\d{16}") String nik,
			@NotBlank @Size(max = 120) String namaTerjamin, @NotNull @Positive BigDecimal plafond,
			@NotNull @Min(1) @Max(600) Integer tenorBulan, @PositiveOrZero @DecimalMax("1") BigDecimal marginPerTahun,
			@NotNull LocalDate tanggalAkad, @NotNull AsalData asalData,
			@NotBlank @Pattern(regexp = "[A-Za-z]{2,10}") String kodeCabang) {

		PermohonanService.SubmitInput input() {
			return new PermohonanService.SubmitInput(pksId, nik, namaTerjamin, plafond, tenorBulan, marginPerTahun,
					tanggalAkad, asalData, kodeCabang);
		}
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public PermohonanService.PermohonanView submit(@Valid @RequestBody PermohonanRequest request) {
		return permohonanService.submitWeb(request.input());
	}

	@GetMapping
	public List<PermohonanService.PermohonanView> daftar(@RequestParam(required = false) StatusPermohonan status) {
		return permohonanService.daftar(status);
	}

	@GetMapping("/{id}")
	public PermohonanService.PermohonanView detail(@PathVariable Long id) {
		return permohonanService.detail(id);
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
