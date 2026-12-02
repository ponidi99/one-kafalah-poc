package id.co.pgi.onekafalah.originasi.infra.kafka;

import id.co.pgi.onekafalah.originasi.app.ConnectionRegistryService;
import id.co.pgi.onekafalah.originasi.app.OutboxWriter;
import id.co.pgi.onekafalah.originasi.domain.konfigurasi.TipeKonfigurasi;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Konsumen {@code config.changed} (docs/02 §4): tipe KONEKSI → evict cache Connection Registry. Menjamin instance lain
 * (atau approve yang tidak lewat service ini) juga memakai koneksi baru. Pesan rusak di-log lalu dilewati.
 */
@Component
public class ConfigChangedListener {

	private static final Logger log = LoggerFactory.getLogger(ConfigChangedListener.class);

	private final ConnectionRegistryService registry;
	private final JsonMapper mapper;

	public ConfigChangedListener(ConnectionRegistryService registry, JsonMapper mapper) {
		this.registry = registry;
		this.mapper = mapper;
	}

	@KafkaListener(topics = OutboxWriter.TOPIC_CONFIG_CHANGED, groupId = "${spring.application.name}-config-cache")
	public void terima(String payload) {
		JsonNode data;
		try {
			data = mapper.readTree(payload).path("data");
		}
		catch (RuntimeException ex) {
			log.warn("Pesan config.changed tidak bisa dibaca, dilewati: {}", ex.toString());
			return;
		}
		String tipe = data.path("tipe").asString("");
		String kode = data.path("kode").asString("");
		if (TipeKonfigurasi.KONEKSI.name().equals(tipe) && !kode.isBlank()) {
			registry.evict(kode);
		}
	}
}
