package id.co.pgi.onekafalah.originasi.api;

import id.co.pgi.onekafalah.originasi.app.KonfigurasiAkses;
import id.co.pgi.onekafalah.originasi.app.ResetDemoService;
import id.co.pgi.onekafalah.originasi.infra.security.CurrentUser;
import id.co.pgi.onekafalah.originasi.infra.security.UserContext;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** Admin demo (docs/02 §6) – hanya ada di profil docker/demo; di profil lain endpoint ini 404. */
@RestController
@Profile({ "docker", "demo" })
public class AdminController {

	private final ResetDemoService service;

	public AdminController(ResetDemoService service) {
		this.service = service;
	}

	@PostMapping("/api/admin/reset-demo")
	public ResetDemoService.Hasil resetDemo() {
		CurrentUser user = UserContext.get();
		if (user.isAnonymous() || !user.hasRole(KonfigurasiAkses.MAKER)) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN,
					"Reset demo membutuhkan role " + KonfigurasiAkses.MAKER + ".");
		}
		return service.reset();
	}
}
