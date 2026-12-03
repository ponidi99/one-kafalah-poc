package id.co.pgi.onekafalah.klaim.infra.kafka;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import id.co.pgi.onekafalah.klaim.infra.koneksi.FahTopicResolver;
import id.co.pgi.onekafalah.klaim.infra.matriks.MatriksClient;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class ConfigChangedListenerTest {

	private final FahTopicResolver resolver = mock();
	private final MatriksClient matriks = mock();
	private final ConfigChangedListener listener = new ConfigChangedListener(resolver, matriks,
			JsonMapper.builder().build());

	@Test
	void koneksiMembuangCacheTopic() {
		listener.terima("""
				{"eventType":"ConfigChanged","data":{"tipe":"KONEKSI","kode":"FAH_TOPIC","versi":2}}""");
		verify(resolver).evict();
		verify(matriks, never()).evict();
	}

	@Test
	void matriksMembuangCacheLevel() {
		listener.terima("""
				{"eventType":"ConfigChanged","data":{"tipe":"MATRIKS","kode":"KLAIM","versi":2}}""");
		verify(matriks).evict();
		verify(resolver, never()).evict();
	}

	@Test
	void pksTidakMembuangCache() {
		listener.terima("""
				{"eventType":"ConfigChanged","data":{"tipe":"PKS","kode":"1","versi":2}}""");
		verify(resolver, never()).evict();
		verify(matriks, never()).evict();
	}

	@Test
	void pesanRusakMembuangSemua() {
		listener.terima("bukan json");
		verify(resolver).evict();
		verify(matriks).evict();
	}
}
