package id.co.pgi.onekafalah.sertifikatijk.infra.security;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Identitas pemanggil untuk POC: dari header {@code X-User} dan {@code X-Roles} (dipisah koma). Tanpa SSO.
 * Role dinormalisasi: di-trim dan huruf besar, mis. {@code "kepala_cabang, ADMIN"} → {@code [KEPALA_CABANG, ADMIN]}.
 */
public record CurrentUser(String username, Set<String> roles) {

	public static final String ANONYMOUS = "anonymous";
	public static final CurrentUser ANONYMOUS_USER = new CurrentUser(ANONYMOUS, Set.of());

	public CurrentUser {
		username = username == null || username.isBlank() ? ANONYMOUS : username.trim();
		roles = roles == null ? Set.of() : Collections.unmodifiableSet(new LinkedHashSet<>(roles));
	}

	public static CurrentUser fromHeaders(String user, String rolesHeader) {
		Set<String> roles = rolesHeader == null ? Set.of()
				: Arrays.stream(rolesHeader.split(","))
					.map(String::trim)
					.filter(r -> !r.isEmpty())
					.map(String::toUpperCase)
					.collect(Collectors.toCollection(LinkedHashSet::new));
		return new CurrentUser(user, roles);
	}

	public boolean isAnonymous() {
		return ANONYMOUS.equals(username);
	}

	public boolean hasRole(String role) {
		return role != null && roles.contains(role.trim().toUpperCase());
	}

	public boolean hasAnyRole(String... candidates) {
		return Arrays.stream(candidates).anyMatch(this::hasRole);
	}
}
