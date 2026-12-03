package id.co.pgi.onekafalah.originasi.domain.koneksi;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;
import org.junit.jupiter.api.Test;

class KoneksiValidatorTest {

	private static final Set<String> SECRET = Set.of("ODS_PASSWORD");

	private static KoneksiAktif k(String tipe, String url, String user, String secret, int timeout, int retry) {
		return new KoneksiAktif("X", tipe, url, user, secret, timeout, retry, 1);
	}

	@Test
	void nilaiSeedDanAlternatifDemoValid() {
		assertThat(KoneksiValidator.periksa(k("REST", "http://wiremock-ifgid:8080/b", null, null, 3000, 2), SECRET))
			.isEmpty();
		assertThat(KoneksiValidator.periksa(
				k("DATABASE", "jdbc:postgresql://postgres:5432/ods_jamsyar", "onekafalah", "ODS_PASSWORD", 5000, 1),
				SECRET))
			.isEmpty();
		assertThat(KoneksiValidator.periksa(k("KAFKA_TOPIC", "fah.jurnal.v2", null, null, 3000, 1), SECRET)).isEmpty();
	}

	@Test
	void databaseHanyaPostgresDanSecretRefDiizinkan() {
		assertThat(KoneksiValidator.periksa(k("DATABASE", "jdbc:h2:mem:x", "sa", "ODS_PASSWORD", 5000, 1), SECRET))
			.hasSize(1);
		assertThat(KoneksiValidator.periksa(
				k("DATABASE", "jdbc:postgresql://postgres:5432/ods_jpas", "onekafalah", "DB_PASSWORD", 5000, 1), SECRET))
			.singleElement()
			.asString()
			.contains("secretRef");
	}

	@Test
	void restTopicTimeoutDanRetryDiperiksa() {
		assertThat(KoneksiValidator.periksa(k("REST", "ftp://x/a", null, null, 3000, 1), SECRET)).hasSize(1);
		assertThat(KoneksiValidator.periksa(k("KAFKA_TOPIC", "fah jurnal", null, null, 3000, 1), SECRET)).hasSize(1);
		assertThat(KoneksiValidator.periksa(k("REST", "http://a:8080/a", null, null, 10, 9), SECRET)).hasSize(2);
	}

	@Test
	void namaDatabaseDariUrlJdbc() {
		assertThat(KoneksiValidator.namaDatabase("jdbc:postgresql://postgres:5432/ods_jamsyar")).isEqualTo("ods_jamsyar");
		assertThat(KoneksiValidator.namaDatabase("jdbc:postgresql://localhost/ods_jpas?ssl=false")).isEqualTo("ods_jpas");
	}
}
