package id.co.pgi.onekafalah.sertifikatijk.infra.koneksi;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientResponseException;

/**
 * Topic jurnal FAH aktif = koneksi {@code FAH_TOPIC} di Connection Registry originasi (docs/01 §6.3), dibaca saat publish.
 * Nilai di-cache di memori dan dibuang saat {@code config.changed} tipe KONEKSI ({@link #evict()}); TTL hanya jaring
 * pengaman bila event terlewat. Registry tidak terjangkau (404/timeout/isi tidak valid) → topic default dari
 * application.yml, WARN sekali sampai registry terbaca lagi; default di-cache singkat agar registry dicoba ulang.
 */
@Component
public class FahTopicResolver {

	private static final Logger log = LoggerFactory.getLogger(FahTopicResolver.class);

	public static final String KODE = "FAH_TOPIC";
	static final Duration TTL_REGISTRY = Duration.ofMinutes(5);
	static final Duration TTL_DEFAULT = Duration.ofSeconds(30);
	/** Nama topic Kafka yang sah. */
	private static final Pattern TOPIC_SAH = Pattern.compile("[A-Za-z0-9._-]{1,249}");

	private record Cache(String topic, Instant kedaluwarsa) {
	}

	private final KoneksiClient client;
	private final String topicDefault;
	private final Clock clock;
	private final AtomicBoolean sudahWarn = new AtomicBoolean();
	private volatile Cache cache;

	public FahTopicResolver(KoneksiClient client, @Value("${onekafalah.fah.topic-default}") String topicDefault,
			Clock clock) {
		this.client = client;
		this.topicDefault = topicDefault;
		this.clock = clock;
	}

	public String topicAktif() {
		Instant sekarang = clock.instant();
		Cache c = cache;
		if (c != null && sekarang.isBefore(c.kedaluwarsa())) {
			return c.topic();
		}
		String topic;
		Duration ttl;
		try {
			topic = client.urlAktif(KODE);
			if (!TOPIC_SAH.matcher(topic).matches()) {
				throw new IllegalStateException("bukan nama topic Kafka yang sah: " + topic);
			}
			ttl = TTL_REGISTRY;
			sudahWarn.set(false);
			if (c == null || !topic.equals(c.topic())) {
				log.info("Topic FAH aktif dari Connection Registry: {}", topic);
			}
		}
		catch (RuntimeException ex) {
			topic = topicDefault;
			ttl = TTL_DEFAULT;
			if (sudahWarn.compareAndSet(false, true)) {
				log.warn("Connection Registry {} tidak terbaca ({}); memakai topic default {}", KODE, ringkas(ex),
						topicDefault);
			}
			else {
				log.debug("Connection Registry {} masih tidak terbaca: {}", KODE, ringkas(ex));
			}
		}
		cache = new Cache(topic, sekarang.plus(ttl));
		return topic;
	}

	/** Dipanggil saat {@code config.changed} KONEKSI: publish berikutnya membaca registry lagi. */
	public void evict() {
		cache = null;
	}

	private static String ringkas(RuntimeException ex) {
		return ex instanceof RestClientResponseException r ? "HTTP " + r.getStatusCode().value() : ex.toString();
	}
}
