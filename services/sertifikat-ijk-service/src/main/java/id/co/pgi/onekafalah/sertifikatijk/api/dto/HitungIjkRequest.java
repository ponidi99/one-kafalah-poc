package id.co.pgi.onekafalah.sertifikatijk.api.dto;

import id.co.pgi.onekafalah.sertifikatijk.domain.ijk.MetodeIjk;
import id.co.pgi.onekafalah.sertifikatijk.domain.ijk.SkemaAngsuran;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import java.math.BigDecimal;
import org.jspecify.annotations.Nullable;

/** Body {@code POST /api/ijk/hitung} (docs/02-API-EVENTS.md §2). */
public record HitungIjkRequest(@NotNull @Positive BigDecimal plafond, @NotNull @Min(1) @Max(600) Integer tenorBulan,
		@Nullable @PositiveOrZero BigDecimal marginPerTahun, @NotNull @Valid Params params) {

	public record Params(@NotNull @DecimalMin("0") @DecimalMax("1") BigDecimal coverage, @NotNull MetodeIjk metodeIjk,
			@Nullable SkemaAngsuran skemaAngsuran, @NotNull @PositiveOrZero BigDecimal tarifIjkPerTahun,
			@Nullable @PositiveOrZero BigDecimal biayaMeterai, @Nullable @PositiveOrZero BigDecimal biayaAdministrasi) {
	}
}
