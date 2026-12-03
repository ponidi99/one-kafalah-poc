package id.co.pgi.onekafalah.klaim.api;

import id.co.pgi.onekafalah.klaim.infra.outbox.OutboxEvent;
import id.co.pgi.onekafalah.klaim.infra.persistence.OutboxEventRepository;
import java.util.List;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/** Event terpublikasi (layar monitor, docs/02 §3): envelope + {@code topic} Kafka sebenarnya, 100 terbaru. */
@RestController
public class OutboxController {

	private final OutboxEventRepository repository;
	private final JsonMapper mapper;

	public OutboxController(OutboxEventRepository repository, JsonMapper mapper) {
		this.repository = repository;
		this.mapper = mapper;
	}

	@GetMapping("/api/outbox")
	@Transactional(readOnly = true)
	public List<JsonNode> terkirim() {
		return repository.findTop100ByStatusOrderByDibuatPadaDesc(OutboxEvent.TERKIRIM).stream().map(e -> {
			ObjectNode n = (ObjectNode) mapper.readTree(e.getPayload());
			n.put("topic", e.getTopic());
			return (JsonNode) n;
		}).toList();
	}
}
