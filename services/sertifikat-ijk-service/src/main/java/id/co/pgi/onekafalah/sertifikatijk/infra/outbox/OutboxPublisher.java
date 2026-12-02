package id.co.pgi.onekafalah.sertifikatijk.infra.outbox;

import id.co.pgi.onekafalah.sertifikatijk.app.OutboxWriter;
import id.co.pgi.onekafalah.sertifikatijk.infra.koneksi.FahTopicResolver;
import id.co.pgi.onekafalah.sertifikatijk.infra.persistence.OutboxEventRepository;
import id.co.pgi.onekafalah.sertifikatijk.infra.web.CorrelationIdFilter;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Publisher transactional outbox: tiap 1 detik mengirim baris {@code BARU} ke Kafka lalu menandai {@code TERKIRIM}.
 * Gagal kirim → baris tetap {@code BARU} dan dicoba lagi di tick berikutnya (at-least-once; consumer idempoten
 * berdasarkan {@code eventId}). Disalin dari originasi-service (commit 8c82cbd); tambahan: baris bertopic logis
 * {@link OutboxWriter#TOPIC_FAH} dikirim ke topic FAH aktif dari Connection Registry, di-resolve saat publish.
 */
@Component
public class OutboxPublisher {

	private static final Logger log = LoggerFactory.getLogger(OutboxPublisher.class);
	static final int BATAS_BATCH = 50;
	static final long TIMEOUT_KIRIM_DETIK = 5;

	private final OutboxEventRepository repository;
	private final KafkaTemplate<String, String> kafkaTemplate;
	private final JsonMapper mapper;
	private final Clock clock;
	private final FahTopicResolver fahTopicResolver;

	public OutboxPublisher(OutboxEventRepository repository, KafkaTemplate<String, String> kafkaTemplate,
			JsonMapper mapper, Clock clock, FahTopicResolver fahTopicResolver) {
		this.fahTopicResolver = fahTopicResolver;
		this.repository = repository;
		this.kafkaTemplate = kafkaTemplate;
		this.mapper = mapper;
		this.clock = clock;
	}

	@Scheduled(fixedDelay = 1000, initialDelay = 5000)
	@Transactional
	public void publikasikan() {
		List<OutboxEvent> batch = repository.ambilBatchBaru(BATAS_BATCH);
		for (OutboxEvent event : batch) {
			String correlationId = correlationId(event);
			if (correlationId != null) {
				MDC.put(CorrelationIdFilter.MDC_KEY, correlationId);
			}
			try {
				String topic = OutboxWriter.TOPIC_FAH.equals(event.getTopic()) ? fahTopicResolver.topicAktif()
						: event.getTopic();
				ProducerRecord<String, String> record = new ProducerRecord<>(topic, event.getKunci(),
						event.getPayload());
				if (correlationId != null) {
					record.headers().add(CorrelationIdFilter.HEADER, correlationId.getBytes(StandardCharsets.UTF_8));
				}
				kafkaTemplate.send(record).get(TIMEOUT_KIRIM_DETIK, TimeUnit.SECONDS);
				event.tandaiTerkirim(OffsetDateTime.now(clock), topic);
				log.info("Outbox {} terkirim ke topic {}", event.getId(), topic);
			}
			catch (InterruptedException ex) {
				Thread.currentThread().interrupt();
				return;
			}
			catch (Exception ex) {
				log.warn("Outbox {} gagal dikirim ke topic {} (dicoba lagi): {}", event.getId(), event.getTopic(),
						ex.toString());
			}
			finally {
				MDC.remove(CorrelationIdFilter.MDC_KEY);
			}
		}
	}

	private String correlationId(OutboxEvent event) {
		try {
			JsonNode node = mapper.readTree(event.getPayload()).get("correlationId");
			return node == null || node.isNull() ? null : node.asString();
		}
		catch (RuntimeException ex) {
			return null;
		}
	}
}
