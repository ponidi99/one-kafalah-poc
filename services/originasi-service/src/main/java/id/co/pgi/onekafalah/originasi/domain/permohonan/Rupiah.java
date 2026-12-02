package id.co.pgi.onekafalah.originasi.domain.permohonan;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/** Format uang untuk pesan rules: {@code Rp 1.234.567} (CLAUDE.md). */
public final class Rupiah {

	private Rupiah() {
	}

	public static String format(BigDecimal nilai) {
		DecimalFormat f = new DecimalFormat("#,##0", DecimalFormatSymbols.getInstance(Locale.forLanguageTag("id-ID")));
		return "Rp " + f.format(nilai.setScale(0, RoundingMode.HALF_UP));
	}
}
