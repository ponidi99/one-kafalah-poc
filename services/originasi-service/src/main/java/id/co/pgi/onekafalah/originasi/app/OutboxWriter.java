package id.co.pgi.onekafalah.originasi.app;

import id.co.pgi.onekafalah.originasi.infra.outbox.OutboxEvent;
import id.co.pgi.onekafalah.originasi.infra.persistence.OutboxEventRepository;
import id.co.pgi.onekafalah.originasi.infra.web.CorrelationIdFilter;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * Menyimpan event ke outbox_event dalam transaksi pemanggil, dengan envelope docs/02 §4:
 * {@code eventId, eventType, version, occurredAt, source, correlationId, data}.
 */
@Service
public class OutboxWriter {

	public static final String TOPIC_CONFIG_CHANGED = "config.changed";
	public static final String SOURCE = "originasi-service";

	private final OutboxEventRepository repository;
	private final JsonMapper mapper;
	private final Clock clock;

	public OutboxWriter(OutboxEventRepository repository, JsonMapper mapper, Clock clock) {
		this.repository = repository;
		this.mapper = mapper;
		this.clock = clock;
	}

	public OutboxEvent tulis(String topic, String kunci, String eventType, Object data) {
		UUID eventId = UUID.randomUUID();
		OffsetDateTime sekarang = OffsetDateTime.now(clock);
		String correlationId = CorrelationIdFilter.current();
		ObjectNode envelope = mapper.createObjectNode();
		envelope.put("eventId", eventId.toString());
		envelope.put("eventType", eventType);
		envelope.put("version", 1);
		envelope.put("occurredAt", sekarang.toString());
		envelope.put("source", SOURCE);
		envelope.put("correlationId", correlationId != null ? correlationId : UUID.randomUUID().toString());
		envelope.set("data", mapper.valueToTree(data));
		return repository.save(new OutboxEvent(eventId, topic, kunci, mapper.writeValueAsString(envelope), sekarang));
	}
}
