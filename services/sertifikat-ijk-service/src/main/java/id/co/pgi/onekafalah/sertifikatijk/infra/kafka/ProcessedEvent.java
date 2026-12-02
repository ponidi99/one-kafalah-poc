package id.co.pgi.onekafalah.sertifikatijk.infra.kafka;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import java.util.UUID;

/** eventId yang sudah diproses consumer (idempotensi at-least-once). */
@Entity
@Table(name = "processed_event")
public class ProcessedEvent {

	@Id
	@Column(name = "event_id")
	private UUID eventId;

	@Column(nullable = false, length = 80)
	private String topic;

	@Column(name = "diproses_pada", nullable = false)
	private OffsetDateTime diprosesPada;

	protected ProcessedEvent() {
	}

	public ProcessedEvent(UUID eventId, String topic, OffsetDateTime diprosesPada) {
		this.eventId = eventId;
		this.topic = topic;
		this.diprosesPada = diprosesPada;
	}

	public UUID getEventId() {
		return eventId;
	}

	public String getTopic() {
		return topic;
	}
}
