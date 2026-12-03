package id.co.pgi.onekafalah.klaim.domain.klaim;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/** Format uang untuk pesan rules dan PDF: {@code Rp 1.234.567}. */
public final class Rupiah {

	private Rupiah() {
	}

	public static String format(BigDecimal nilai) {
		DecimalFormat df = new DecimalFormat("#,##0", DecimalFormatSymbols.getInstance(Locale.forLanguageTag("id-ID")));
		return "Rp " + df.format(nilai.setScale(0, RoundingMode.HALF_UP));
	}
}
