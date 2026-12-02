package id.co.pgi.onekafalah.originasi.infra.kafka;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import id.co.pgi.onekafalah.originasi.app.ConnectionRegistryService;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class ConfigChangedListenerTest {

	private final ConnectionRegistryService registry = mock();
	private final ConfigChangedListener listener = new ConfigChangedListener(registry, JsonMapper.builder().build());

	@Test
	void koneksiEvictKode() {
		listener.terima("""
				{"eventId":"e1","eventType":"ConfigChanged","version":1,"source":"originasi-service",
				 "data":{"tipe":"KONEKSI","kode":"IFG_ID","versi":2}}""");
		verify(registry).evict("IFG_ID");
	}

	@Test
	void tipeLainDanPesanRusakDiabaikan() {
		listener.terima("{\"data\":{\"tipe\":\"PKS\",\"kode\":\"1\",\"versi\":2}}");
		listener.terima("bukan json");
		verify(registry, never()).evict(any());
	}
}
