package id.co.pgi.onekafalah.klaim.api.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;
import java.time.LocalDate;

/** Body {@code POST /api/klaim/validasi} dan {@code POST /api/klaim} (docs/02 §3). */
public record KlaimRequest(
		@NotBlank String nomorSertifikat,
		@NotNull @Min(1) @Max(5) Integer kolektibilitas,
		@NotNull @Min(0) Integer hariTunggakan,
		@NotNull LocalDate tanggalWanprestasi,
		@NotNull @Positive BigDecimal outstandingPokok,
		@NotNull @Positive BigDecimal nilaiDiajukan) {
}
