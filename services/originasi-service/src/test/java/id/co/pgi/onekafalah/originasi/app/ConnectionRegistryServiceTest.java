package id.co.pgi.onekafalah.originasi.app;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import id.co.pgi.onekafalah.originasi.domain.koneksi.Koneksi;
import id.co.pgi.onekafalah.originasi.domain.konfigurasi.TipeKonfigurasi;
import id.co.pgi.onekafalah.originasi.infra.persistence.KoneksiRepository;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class ConnectionRegistryServiceTest {

	private final KoneksiRepository repository = mock();
	private final ConnectionRegistryService registry = new ConnectionRegistryService(repository);

	private static Koneksi koneksi(String url, int versi) {
		Koneksi k = mock();
		when(k.getKode()).thenReturn("IFG_ID");
		when(k.getTipe()).thenReturn("REST");
		when(k.getUrl()).thenReturn(url);
		when(k.getTimeoutMs()).thenReturn(3000);
		when(k.getRetry()).thenReturn(2);
		when(k.getVersi()).thenReturn(versi);
		return k;
	}

	@Test
	void dibacaSekaliLaluDariCache() {
		Koneksi a = koneksi("http://wiremock-ifgid:8080/a", 1);
		when(repository.findById("IFG_ID")).thenReturn(Optional.of(a));

		assertThat(registry.aktif("IFG_ID").url()).isEqualTo("http://wiremock-ifgid:8080/a");
		assertThat(registry.aktif("IFG_ID").retry()).isEqualTo(2);
		verify(repository, times(1)).findById("IFG_ID");
	}

	@Test
	void approveKoneksiMengosongkanCacheSehinggaUrlBaruDipakai() {
		Koneksi a = koneksi("http://wiremock-ifgid:8080/a", 1);
		Koneksi b = koneksi("http://wiremock-ifgid:8080/b", 2);
		when(repository.findById("IFG_ID")).thenReturn(Optional.of(a), Optional.of(b));
		registry.aktif("IFG_ID");

		registry.onKonfigurasiDisetujui(new KonfigurasiService.ConfigChanged(TipeKonfigurasi.PKS, "IFG_ID", 2));
		assertThat(registry.aktif("IFG_ID").url()).endsWith("/a");

		registry.onKonfigurasiDisetujui(new KonfigurasiService.ConfigChanged(TipeKonfigurasi.KONEKSI, "IFG_ID", 2));
		assertThat(registry.aktif("IFG_ID").url()).endsWith("/b");
		assertThat(registry.aktif("IFG_ID").versi()).isEqualTo(2);
	}

	@Test
	void kodeTidakTerdaftar409DanTidakDicache() {
		when(repository.findById("XXX")).thenReturn(Optional.empty());
		assertThatThrownBy(() -> registry.aktif("XXX")).isInstanceOfSatisfying(ResponseStatusException.class,
				ex -> assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.CONFLICT));
		assertThatThrownBy(() -> registry.aktif("XXX")).isInstanceOf(ResponseStatusException.class);
		verify(repository, times(2)).findById("XXX");
	}
}
