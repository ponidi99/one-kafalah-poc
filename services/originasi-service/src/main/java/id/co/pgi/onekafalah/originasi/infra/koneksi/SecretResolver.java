package id.co.pgi.onekafalah.originasi.infra.koneksi;

import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/** Password koneksi dari env var bernama {@code secretRef} (tidak pernah disimpan di DB atau di-log). */
@Component
public class SecretResolver {

	private final Environment env;

	public SecretResolver(Environment env) {
		this.env = env;
	}

	/** @return nilai env var, atau {@code null} bila secretRef kosong / env var tidak ada */
	public String password(String secretRef) {
		return secretRef == null || secretRef.isBlank() ? null : env.getProperty(secretRef);
	}
}
