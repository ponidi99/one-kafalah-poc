package id.co.pgi.onekafalah.sertifikatijk.api;

import id.co.pgi.onekafalah.sertifikatijk.app.ResetDemoService;
import id.co.pgi.onekafalah.sertifikatijk.infra.security.CurrentUser;
import id.co.pgi.onekafalah.sertifikatijk.infra.security.UserContext;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** Admin demo (docs/02 §6) – hanya ada di profil docker/demo; di profil lain endpoint ini 404. */
@RestController
@Profile({ "docker", "demo" })
public class AdminController {

	/** Sama dengan originasi dan scripts/reset-demo.sh (X-Roles: ADMIN_KONFIGURASI). */
	static final String ROLE = "ADMIN_KONFIGURASI";

	private final ResetDemoService service;

	public AdminController(ResetDemoService service) {
		this.service = service;
	}

	@PostMapping("/api/admin/reset-demo")
	public ResetDemoService.Hasil resetDemo() {
		CurrentUser user = UserContext.get();
		if (user.isAnonymous() || !user.hasRole(ROLE)) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Reset demo membutuhkan role " + ROLE + ".");
		}
		return service.reset();
	}
}
