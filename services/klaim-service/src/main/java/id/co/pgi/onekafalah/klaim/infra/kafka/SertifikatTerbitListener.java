package id.co.pgi.onekafalah.klaim.infra.kafka;

import id.co.pgi.onekafalah.klaim.app.SertifikatRefService;
import id.co.pgi.onekafalah.klaim.app.SertifikatTerbit;
import id.co.pgi.onekafalah.klaim.infra.web.CorrelationIdFilter;
import java.util.UUID;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Consumer {@code sertifikat.terbit} (envelope docs/02 §4). Pesan rusak dicatat ERROR lalu dilewati agar tidak
 * memblokir partisi; error DB dilempar supaya dicoba ulang error handler Kafka.
 */
@Component
public class SertifikatTerbitListener {

	private static final Logger log = LoggerFactory.getLogger(SertifikatTerbitListener.class);

	private final SertifikatRefService service;
	private final JsonMapper mapper;

	public SertifikatTerbitListener(SertifikatRefService service, JsonMapper mapper) {
		this.service = service;
		this.mapper = mapper;
	}

	@KafkaListener(topics = SertifikatRefService.TOPIC_SERTIFIKAT_TERBIT)
	public void terima(ConsumerRecord<String, String> record) {
		UUID eventId;
		SertifikatTerbit data;
		String klaimParamsJson;
		try {
			JsonNode envelope = mapper.readTree(record.value());
			String cid = teks(envelope, "correlationId");
			if (cid != null) {
				MDC.put(CorrelationIdFilter.MDC_KEY, cid);
			}
			String id = teks(envelope, "eventId");
			if (id == null) {
				throw new IllegalArgumentException("eventId kosong");
			}
			eventId = UUID.fromString(id);
			JsonNode dataNode = envelope.get("data");
			if (dataNode == null || !dataNode.isObject()) {
				throw new IllegalArgumentException("field data kosong");
			}
			data = mapper.treeToValue(dataNode, SertifikatTerbit.class);
			data.validasi();
			JsonNode params = dataNode.get("klaimParams");
			if (params == null || !params.isObject()) {
				throw new IllegalArgumentException("klaimParams kosong");
			}
			klaimParamsJson = mapper.writeValueAsString(params);
		}
		catch (JacksonException | IllegalArgumentException ex) {
			log.error("Pesan {} offset {} tidak valid, dilewati: {}", record.topic(), record.offset(), ex.toString());
			MDC.remove(CorrelationIdFilter.MDC_KEY);
			return;
		}
		try {
			service.terimaSertifikatTerbit(eventId, data, klaimParamsJson);
		}
		finally {
			MDC.remove(CorrelationIdFilter.MDC_KEY);
		}
	}

	private static String teks(JsonNode node, String field) {
		JsonNode v = node.get(field);
		return v == null || v.isNull() ? null : v.asString();
	}
}
