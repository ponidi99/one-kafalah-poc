package id.co.pgi.onekafalah.sertifikatijk.infra.kafka;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import id.co.pgi.onekafalah.sertifikatijk.infra.koneksi.FahTopicResolver;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class ConfigChangedListenerTest {

	private final FahTopicResolver resolver = mock();
	private final ConfigChangedListener listener = new ConfigChangedListener(resolver, JsonMapper.builder().build());

	@Test
	void koneksiMembuangCache() {
		listener.terima("""
				{"eventType":"ConfigChanged","data":{"tipe":"KONEKSI","kode":"FAH_TOPIC","versi":2}}""");
		verify(resolver).evict();
	}

	@Test
	void pksTidakMembuangCache() {
		listener.terima("""
				{"eventType":"ConfigChanged","data":{"tipe":"PKS","kode":"1","versi":2}}""");
		verify(resolver, never()).evict();
	}
}
