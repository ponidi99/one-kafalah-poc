package id.co.pgi.onekafalah.sertifikatijk.infra.kafka;

import id.co.pgi.onekafalah.sertifikatijk.infra.koneksi.FahTopicResolver;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** {@code config.changed} tipe KONEKSI → buang cache topic FAH, publish berikutnya membaca registry lagi. */
@Component
public class ConfigChangedListener {

	private static final Logger log = LoggerFactory.getLogger(ConfigChangedListener.class);
	public static final String TOPIC = "config.changed";

	private final FahTopicResolver fahTopicResolver;
	private final JsonMapper mapper;

	public ConfigChangedListener(FahTopicResolver fahTopicResolver, JsonMapper mapper) {
		this.fahTopicResolver = fahTopicResolver;
		this.mapper = mapper;
	}

	@KafkaListener(topics = TOPIC)
	public void terima(String payload) {
		try {
			JsonNode data = mapper.readTree(payload).path("data");
			if ("KONEKSI".equals(data.path("tipe").asString(""))) {
				fahTopicResolver.evict();
				log.info("config.changed KONEKSI {} versi {} → cache topic FAH dibuang", data.path("kode").asString(""),
						data.path("versi").asString(""));
			}
		}
		catch (RuntimeException ex) {
			log.warn("config.changed tidak terbaca, cache topic FAH dibuang untuk aman: {}", ex.toString());
			fahTopicResolver.evict();
		}
	}
}
