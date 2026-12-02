package id.co.pgi.onekafalah.sertifikatijk.infra.security;

/**
 * "SecurityContext" sederhana untuk POC (tanpa Spring Security): {@link CurrentUser} per thread request,
 * diisi oleh {@link UserContextFilter}. Di luar request (scheduler, consumer Kafka) bernilai anonymous.
 */
public final class UserContext {

	private static final ThreadLocal<CurrentUser> HOLDER = new ThreadLocal<>();

	private UserContext() {
	}

	public static CurrentUser get() {
		CurrentUser user = HOLDER.get();
		return user != null ? user : CurrentUser.ANONYMOUS_USER;
	}

	public static void set(CurrentUser user) {
		HOLDER.set(user);
	}

	public static void clear() {
		HOLDER.remove();
	}
}
