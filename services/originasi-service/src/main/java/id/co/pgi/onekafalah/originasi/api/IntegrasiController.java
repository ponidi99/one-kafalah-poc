package id.co.pgi.onekafalah.originasi.api;

import id.co.pgi.onekafalah.originasi.app.IntegrationLogService;
import id.co.pgi.onekafalah.originasi.infra.ifgid.IfgIdClient;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Integration log dan uji panggilan IFG ID (docs/02 §1 "Lain-lain"). */
@RestController
@Validated
public class IntegrasiController {

	private final IntegrationLogService integrationLogService;
	private final IfgIdClient ifgIdClient;

	public IntegrasiController(IntegrationLogService integrationLogService, IfgIdClient ifgIdClient) {
		this.integrationLogService = integrationLogService;
		this.ifgIdClient = ifgIdClient;
	}

	public record CifRequest(@NotBlank @Pattern(regexp = "\\d{16}") String nik, @NotBlank @Size(max = 120) String nama) {
	}

	/** Terbaru dulu; {@code limit} = ukuran halaman, total baris di header X-Total-Count. */
	@GetMapping("/api/integration-log")
	public ResponseEntity<List<IntegrationLogService.LogView>> integrationLog(
			@RequestParam(required = false) String kode, @RequestParam(required = false) Boolean sukses,
			@RequestParam(required = false) String correlationId,
			@RequestParam(defaultValue = "50") @Min(1) @Max(200) int limit,
			@RequestParam(defaultValue = "0") @Min(0) int page) {
		Page<IntegrationLogService.LogView> hasil = integrationLogService.cari(kode, sukses, correlationId, page, limit);
		return ResponseEntity.ok()
			.header(AuditController.TOTAL, String.valueOf(hasil.getTotalElements()))
			.body(hasil.getContent());
	}

	/** Pembentukan CIF lewat koneksi IFG_ID aktif (dipakai juga saat submit permohonan). */
	@PostMapping("/api/ifgid/cif")
	public IfgIdClient.CifResult cif(@Valid @RequestBody CifRequest request) {
		return ifgIdClient.buatCif(request.nik(), request.nama());
	}
}
