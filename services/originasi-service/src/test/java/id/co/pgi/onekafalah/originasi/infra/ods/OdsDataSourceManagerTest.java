package id.co.pgi.onekafalah.originasi.infra.ods;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.zaxxer.hikari.HikariDataSource;
import id.co.pgi.onekafalah.originasi.app.ConnectionRegistryService;
import id.co.pgi.onekafalah.originasi.domain.integrasi.IntegrasiGagalException;
import id.co.pgi.onekafalah.originasi.domain.koneksi.KoneksiAktif;
import id.co.pgi.onekafalah.originasi.infra.koneksi.SecretResolver;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** Pool dibuat malas (initializationFailTimeout -1), jadi tidak butuh database. */
class OdsDataSourceManagerTest {

	private final ConnectionRegistryService registry = mock();
	private final SecretResolver secrets = mock();
	private final OdsDataSourceManager manager = new OdsDataSourceManager(registry, secrets);

	private static KoneksiAktif ods(String db, int versi) {
		return new KoneksiAktif("ODS_SOURCE", "DATABASE", "jdbc:postgresql://postgres:5432/" + db, "onekafalah",
				"ODS_PASSWORD", 5000, 1, versi);
	}

	@AfterEach
	void tutup() {
		manager.destroy();
	}

	@Test
	void poolDipakaiUlangSelamaKoneksiSamaDanDibangunUlangSaatBerubah() {
		when(secrets.password("ODS_PASSWORD")).thenReturn("rahasia");
		when(registry.aktif("ODS_SOURCE")).thenReturn(ods("ods_jpas", 1));
		OdsDataSourceManager.Pool a = manager.pool();
		assertThat(manager.pool()).isSameAs(a);
		assertThat(a.sumber()).isEqualTo("ods_jpas");

		when(registry.aktif("ODS_SOURCE")).thenReturn(ods("ods_jamsyar", 2));
		OdsDataSourceManager.Pool b = manager.pool();

		assertThat(b).isNotSameAs(a);
		assertThat(b.sumber()).isEqualTo("ods_jamsyar");
		assertThat(((HikariDataSource) a.dataSource()).isClosed()).isTrue();
		assertThat(((HikariDataSource) b.dataSource()).isClosed()).isFalse();
		assertThat(((HikariDataSource) b.dataSource()).getPoolName()).isEqualTo("ods-v2");
	}

	@Test
	void envVarPasswordTidakAda502() {
		when(registry.aktif("ODS_SOURCE")).thenReturn(ods("ods_jpas", 1));
		assertThatThrownBy(manager::pool).isInstanceOf(IntegrasiGagalException.class);
	}
}
