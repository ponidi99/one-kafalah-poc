package id.co.pgi.onekafalah.originasi.app;

import id.co.pgi.onekafalah.originasi.domain.konfigurasi.KonfigurasiDraft;
import id.co.pgi.onekafalah.originasi.infra.security.CurrentUser;
import id.co.pgi.onekafalah.originasi.infra.security.UserContext;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Pemeriksaan role dan aturan maker-checker konfigurasi (docs/01 §6.1). */
public final class KonfigurasiAkses {

	public static final String MAKER = "ADMIN_KONFIGURASI";
	public static final String APPROVER = "APPROVER_KONFIGURASI";

	private KonfigurasiAkses() {
	}

	/** Pembuat dan pengaju draft. */
	public static CurrentUser maker() {
		return wajibRole(MAKER);
	}

	/** Pemutus draft: role approver dan bukan pembuat draft. */
	public static CurrentUser checker(KonfigurasiDraft draft) {
		CurrentUser user = wajibRole(APPROVER);
		if (user.username().equalsIgnoreCase(draft.getDibuatOleh())) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN,
					"Maker-checker: draft tidak boleh diputus oleh pembuatnya (" + draft.getDibuatOleh() + ").");
		}
		return user;
	}

	private static CurrentUser wajibRole(String role) {
		CurrentUser user = UserContext.get();
		if (user.isAnonymous() || !user.hasRole(role)) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Aksi ini membutuhkan role " + role + ".");
		}
		return user;
	}
}
