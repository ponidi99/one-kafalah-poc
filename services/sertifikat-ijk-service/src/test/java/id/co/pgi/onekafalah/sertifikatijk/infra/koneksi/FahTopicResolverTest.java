package id.co.pgi.onekafalah.sertifikatijk.infra.koneksi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.http.HttpStatus;

class FahTopicResolverTest {

	/** Clock yang bisa dimajukan. */
	static final class JamUji extends Clock {
		Instant sekarang = Instant.parse("2026-12-08T02:00:00Z");

		void maju(Duration d) {
			sekarang = sekarang.plus(d);
		}

		@Override
		public ZoneId getZone() {
			return ZoneOffset.UTC;
		}

		@Override
		public Clock withZone(ZoneId zone) {
			return this;
		}

		@Override
		public Instant instant() {
			return sekarang;
		}
	}

	private final KoneksiClient client = mock();
	private final JamUji jam = new JamUji();
	private final FahTopicResolver resolver = new FahTopicResolver(client, "fah.jurnal.v1", jam);

	@Test
	void nilaiRegistryDiCacheSampaiEvict() {
		when(client.urlAktif("FAH_TOPIC")).thenReturn("fah.jurnal.v2", "fah.jurnal.v3");

		assertThat(resolver.topicAktif()).isEqualTo("fah.jurnal.v2");
		assertThat(resolver.topicAktif()).isEqualTo("fah.jurnal.v2");
		verify(client, times(1)).urlAktif("FAH_TOPIC");

		resolver.evict();
		assertThat(resolver.topicAktif()).isEqualTo("fah.jurnal.v3");
		verify(client, times(2)).urlAktif("FAH_TOPIC");
	}

	@Test
	void registry404PakaiDefaultLaluDicobaLagiSetelahTtlDefault() {
		when(client.urlAktif("FAH_TOPIC")).thenThrow(new HttpClientErrorException(HttpStatus.NOT_FOUND))
			.thenReturn("fah.jurnal.v2");

		assertThat(resolver.topicAktif()).isEqualTo("fah.jurnal.v1");
		assertThat(resolver.topicAktif()).isEqualTo("fah.jurnal.v1");
		verify(client, times(1)).urlAktif("FAH_TOPIC");

		jam.maju(FahTopicResolver.TTL_DEFAULT.plusSeconds(1));
		assertThat(resolver.topicAktif()).isEqualTo("fah.jurnal.v2");
	}

	@Test
	void nilaiRegistryBukanNamaTopicPakaiDefault() {
		when(client.urlAktif("FAH_TOPIC")).thenReturn("kafka://bukan topic");

		assertThat(resolver.topicAktif()).isEqualTo("fah.jurnal.v1");
	}

	@Test
	void ttlRegistrySebagaiJaringPengaman() {
		when(client.urlAktif("FAH_TOPIC")).thenReturn("fah.jurnal.v1", "fah.jurnal.v2");

		resolver.topicAktif();
		jam.maju(FahTopicResolver.TTL_REGISTRY.plusSeconds(1));
		assertThat(resolver.topicAktif()).isEqualTo("fah.jurnal.v2");
	}
}
