package id.co.pgi.onekafalah.sertifikatijk.domain.ijk;

import java.math.BigDecimal;
import org.jspecify.annotations.Nullable;

/**
 * Input perhitungan IJK (docs/01 §5.2). {@code skemaAngsuran} wajib untuk OUTSTANDING; {@code marginPerTahun} wajib
 * untuk ANUITAS.
 */
public record IjkInput(BigDecimal plafond, int tenorBulan, @Nullable BigDecimal marginPerTahun, BigDecimal coverage,
		MetodeIjk metodeIjk, @Nullable SkemaAngsuran skemaAngsuran, BigDecimal tarifIjkPerTahun,
		BigDecimal biayaMeterai, BigDecimal biayaAdministrasi) {
}
