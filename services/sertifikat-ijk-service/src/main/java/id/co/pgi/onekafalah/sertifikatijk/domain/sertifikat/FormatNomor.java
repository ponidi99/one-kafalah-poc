package id.co.pgi.onekafalah.sertifikatijk.domain.sertifikat;

import java.time.LocalDate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Format nomor dari parameter PKS ({@code formatNomorSertifikat}, mis. {@code SK/{CABANG}/{YYYY}{MM}/{SEQ6}}).
 * Token {@code {CABANG} {YYYY} {MM}} di-resolve dulu menjadi {@link #prefix()} – kunci sequence di tabel
 * {@code nomor_urut}, sehingga urutan mulai dari 1 lagi per cabang/periode – lalu {@code {SEQn}} diisi nomor urut
 * dengan n digit (nol di depan). Tepat satu token SEQ wajib ada.
 */
public final class FormatNomor {

	private static final Pattern SEQ = Pattern.compile("\\{SEQ(\\d)}");
	private static final Pattern TOKEN_SISA = Pattern.compile("\\{[A-Z0-9]+}");

	private final String prefix;
	private final int digit;

	private FormatNomor(String prefix, int digit) {
		this.prefix = prefix;
		this.digit = digit;
	}

	/** @throws IllegalArgumentException bila format kosong, tanpa/lebih dari satu {SEQn}, atau ada token tak dikenal */
	public static FormatNomor resolve(String format, String kodeCabang, LocalDate tanggal) {
		if (format == null || format.isBlank()) {
			throw new IllegalArgumentException("Format nomor kosong");
		}
		String hasil = format.replace("{CABANG}", kodeCabang)
			.replace("{YYYY}", String.format("%04d", tanggal.getYear()))
			.replace("{MM}", String.format("%02d", tanggal.getMonthValue()));
		Matcher m = SEQ.matcher(hasil);
		if (!m.find()) {
			throw new IllegalArgumentException("Format nomor tanpa token {SEQn}: " + format);
		}
		int digit = Integer.parseInt(m.group(1));
		if (m.find() || digit < 1) {
			throw new IllegalArgumentException("Format nomor harus punya tepat satu {SEQn} (n ≥ 1): " + format);
		}
		if (TOKEN_SISA.matcher(SEQ.matcher(hasil).replaceAll("")).find()) {
			throw new IllegalArgumentException("Format nomor berisi token tak dikenal: " + format);
		}
		return new FormatNomor(hasil, digit);
	}

	/** Format dengan token selain SEQ sudah di-resolve, mis. {@code SK/JKT/202612/{SEQ6}}. */
	public String prefix() {
		return prefix;
	}

	public String nomor(long urut) {
		String angka = String.format("%0" + digit + "d", urut);
		if (angka.length() > digit) {
			throw new IllegalStateException("Nomor urut " + urut + " melebihi " + digit + " digit untuk " + prefix);
		}
		return SEQ.matcher(prefix).replaceFirst(angka);
	}
}
