package id.co.pgi.onekafalah.originasi.domain.koneksi;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Validasi isi draft koneksi per tipe. DATABASE dibatasi ke driver PostgreSQL agar URL JDBC tidak bisa memuat driver
 * lain; {@code secretRef} harus salah satu env var yang diizinkan (password tidak pernah ada di DB).
 */
public final class KoneksiValidator {

	static final Pattern JDBC_POSTGRES = Pattern.compile("^jdbc:postgresql://[A-Za-z0-9.-]+(:\\d{1,5})?/([A-Za-z0-9_]+)(\\?.*)?$");
	static final Pattern TOPIC = Pattern.compile("^[A-Za-z0-9._-]{1,249}$");
	public static final int TIMEOUT_MIN = 100;
	public static final int TIMEOUT_MAKS = 60_000;
	public static final int RETRY_MAKS = 5;

	private KoneksiValidator() {
	}

	/** @return daftar pesan kesalahan; kosong bila valid */
	public static List<String> periksa(KoneksiAktif k, Set<String> secretRefDiizinkan) {
		List<String> salah = new ArrayList<>();
		String url = k.url() == null ? "" : k.url().strip();
		switch (TipeKoneksi.dari(k.tipe())) {
			case REST -> {
				if (!urlHttp(url)) {
					salah.add("url harus URL http/https yang valid.");
				}
			}
			case DATABASE -> {
				if (!JDBC_POSTGRES.matcher(url).matches()) {
					salah.add("url harus berformat jdbc:postgresql://host:port/database.");
				}
				if (k.username() == null || k.username().isBlank()) {
					salah.add("username wajib untuk koneksi DATABASE.");
				}
				if (k.secretRef() == null || !secretRefDiizinkan.contains(k.secretRef())) {
					salah.add("secretRef harus salah satu dari " + secretRefDiizinkan + ".");
				}
			}
			case KAFKA_TOPIC -> {
				if (!TOPIC.matcher(url).matches()) {
					salah.add("url (nama topic) hanya boleh huruf, angka, '.', '_' atau '-'.");
				}
			}
		}
		if (k.timeoutMs() < TIMEOUT_MIN || k.timeoutMs() > TIMEOUT_MAKS) {
			salah.add("timeoutMs harus " + TIMEOUT_MIN + "–" + TIMEOUT_MAKS + ".");
		}
		if (k.retry() < 0 || k.retry() > RETRY_MAKS) {
			salah.add("retry harus 0–" + RETRY_MAKS + ".");
		}
		return salah;
	}

	/** Nama database dari URL JDBC PostgreSQL (dipakai sebagai {@code sumber} ODS). */
	public static String namaDatabase(String jdbcUrl) {
		var m = JDBC_POSTGRES.matcher(jdbcUrl == null ? "" : jdbcUrl.strip());
		return m.matches() ? m.group(2) : jdbcUrl;
	}

	private static boolean urlHttp(String url) {
		try {
			URI u = URI.create(url);
			return ("http".equals(u.getScheme()) || "https".equals(u.getScheme())) && u.getHost() != null;
		}
		catch (IllegalArgumentException ex) {
			return false;
		}
	}
}
