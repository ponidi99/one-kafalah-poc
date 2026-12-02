package id.co.pgi.onekafalah.sertifikatijk.infra.kafka;

import id.co.pgi.onekafalah.sertifikatijk.app.PenjaminanDisetujui;
import id.co.pgi.onekafalah.sertifikatijk.app.TagihanService;
import id.co.pgi.onekafalah.sertifikatijk.infra.web.CorrelationIdFilter;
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
 * Consumer {@code penjaminan.disetujui} (envelope docs/02 §4). Pesan rusak (bukan JSON, eventId/data tidak valid)
 * dicatat ERROR lalu dilewati agar tidak memblokir partisi; error DB dilempar supaya dicoba ulang error handler Kafka.
 */
@Component
public class PenjaminanDisetujuiListener {

	private static final Logger log = LoggerFactory.getLogger(PenjaminanDisetujuiListener.class);

	private final TagihanService tagihanService;
	private final JsonMapper mapper;

	public PenjaminanDisetujuiListener(TagihanService tagihanService, JsonMapper mapper) {
		this.tagihanService = tagihanService;
		this.mapper = mapper;
	}

	@KafkaListener(topics = TagihanService.TOPIC_PENJAMINAN_DISETUJUI)
	public void terima(ConsumerRecord<String, String> record) {
		UUID eventId;
		PenjaminanDisetujui data;
		String dataJson;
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
			data = mapper.treeToValue(dataNode, PenjaminanDisetujui.class);
			data.validasi();
			dataJson = mapper.writeValueAsString(dataNode);
		}
		catch (JacksonException | IllegalArgumentException ex) {
			log.error("Pesan {} offset {} tidak valid, dilewati: {}", record.topic(), record.offset(), ex.toString());
			MDC.remove(CorrelationIdFilter.MDC_KEY);
			return;
		}
		try {
			tagihanService.terimaPenjaminanDisetujui(eventId, data, dataJson);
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
