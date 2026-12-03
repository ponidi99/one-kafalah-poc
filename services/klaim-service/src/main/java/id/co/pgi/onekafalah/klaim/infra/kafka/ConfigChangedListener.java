package id.co.pgi.onekafalah.klaim.infra.kafka;

import id.co.pgi.onekafalah.klaim.infra.koneksi.FahTopicResolver;
import id.co.pgi.onekafalah.klaim.infra.matriks.MatriksClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * {@code config.changed}: KONEKSI → buang cache topic FAH; MATRIKS → buang cache level matriks KLAIM. Pesan tidak
 * terbaca → keduanya dibuang untuk aman.
 */
@Component
public class ConfigChangedListener {

	private static final Logger log = LoggerFactory.getLogger(ConfigChangedListener.class);
	public static final String TOPIC = "config.changed";

	private final FahTopicResolver fahTopicResolver;
	private final MatriksClient matriksClient;
	private final JsonMapper mapper;

	public ConfigChangedListener(FahTopicResolver fahTopicResolver, MatriksClient matriksClient, JsonMapper mapper) {
		this.fahTopicResolver = fahTopicResolver;
		this.matriksClient = matriksClient;
		this.mapper = mapper;
	}

	@KafkaListener(topics = TOPIC)
	public void terima(String payload) {
		try {
			JsonNode data = mapper.readTree(payload).path("data");
			String tipe = data.path("tipe").asString("");
			if ("KONEKSI".equals(tipe)) {
				fahTopicResolver.evict();
				log.info("config.changed KONEKSI {} versi {} → cache topic FAH dibuang", data.path("kode").asString(""),
						data.path("versi").asString(""));
			}
			else if ("MATRIKS".equals(tipe)) {
				matriksClient.evict();
				log.info("config.changed MATRIKS {} versi {} → cache level matriks dibuang",
						data.path("kode").asString(""), data.path("versi").asString(""));
			}
		}
		catch (RuntimeException ex) {
			log.warn("config.changed tidak terbaca, cache topic FAH dan matriks dibuang untuk aman: {}", ex.toString());
			fahTopicResolver.evict();
			matriksClient.evict();
		}
	}
}
