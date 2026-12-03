package id.co.pgi.onekafalah.klaim.infra.outbox;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Disalin dari sertifikat-ijk-service (asal originasi commit 8c82cbd). Baris transactional outbox: ditulis dalam transaksi bisnis, dikirim ke Kafka oleh {@link OutboxPublisher}. */
@Entity
@Table(name = "outbox_event")
public class OutboxEvent {

	public static final String BARU = "BARU";
	public static final String TERKIRIM = "TERKIRIM";

	@Id
	private UUID id;

	@Column(nullable = false, length = 80)
	private String topic;

	@Column(length = 80)
	private String kunci;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(nullable = false, columnDefinition = "jsonb")
	private String payload;

	@Column(nullable = false, length = 10)
	private String status;

	@Column(name = "dibuat_pada", nullable = false)
	private OffsetDateTime dibuatPada;

	@Column(name = "terkirim_pada")
	private OffsetDateTime terkirimPada;

	protected OutboxEvent() {
	}

	public OutboxEvent(UUID id, String topic, String kunci, String payload, OffsetDateTime dibuatPada) {
		this.id = id;
		this.topic = topic;
		this.kunci = kunci;
		this.payload = payload;
		this.status = BARU;
		this.dibuatPada = dibuatPada;
	}

	/** @param topicAktual topic Kafka tujuan sebenarnya (topic logis {@code FAH_TOPIC} diganti hasil resolve). */
	public void tandaiTerkirim(OffsetDateTime waktu, String topicAktual) {
		status = TERKIRIM;
		topic = topicAktual;
		terkirimPada = waktu;
	}

	public UUID getId() {
		return id;
	}

	public String getTopic() {
		return topic;
	}

	public String getKunci() {
		return kunci;
	}

	public String getPayload() {
		return payload;
	}

	public String getStatus() {
		return status;
	}

	public OffsetDateTime getDibuatPada() {
		return dibuatPada;
	}

	public OffsetDateTime getTerkirimPada() {
		return terkirimPada;
	}
}
