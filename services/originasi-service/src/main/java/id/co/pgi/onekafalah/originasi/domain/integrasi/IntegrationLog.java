package id.co.pgi.onekafalah.originasi.domain.integrasi;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Satu percobaan panggilan ke koneksi Connection Registry: endpoint, status, latency, body (JSON). */
@Entity
@Table(name = "integration_log")
public class IntegrationLog {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "kode_koneksi", nullable = false, length = 30)
	private String kodeKoneksi;

	@Column(nullable = false, length = 300)
	private String endpoint;

	@Column(length = 10)
	private String metode;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(name = "request_body", columnDefinition = "jsonb")
	private String requestBody;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(name = "response_body", columnDefinition = "jsonb")
	private String responseBody;

	@Column(name = "http_status")
	private Integer httpStatus;

	@Column(nullable = false)
	private boolean sukses;

	@Column(name = "latency_ms")
	private Integer latencyMs;

	@Column(name = "correlation_id", length = 64)
	private String correlationId;

	@Column(nullable = false)
	private OffsetDateTime waktu;

	protected IntegrationLog() {
	}

	public IntegrationLog(String kodeKoneksi, String endpoint, String metode, String requestBody,
			String responseBody, Integer httpStatus, boolean sukses, Integer latencyMs, String correlationId,
			OffsetDateTime waktu) {
		this.kodeKoneksi = kodeKoneksi;
		this.endpoint = endpoint;
		this.metode = metode;
		this.requestBody = requestBody;
		this.responseBody = responseBody;
		this.httpStatus = httpStatus;
		this.sukses = sukses;
		this.latencyMs = latencyMs;
		this.correlationId = correlationId;
		this.waktu = waktu;
	}

	public Long getId() {
		return id;
	}

	public String getKodeKoneksi() {
		return kodeKoneksi;
	}

	public String getEndpoint() {
		return endpoint;
	}

	public String getMetode() {
		return metode;
	}

	public String getRequestBody() {
		return requestBody;
	}

	public String getResponseBody() {
		return responseBody;
	}

	public Integer getHttpStatus() {
		return httpStatus;
	}

	public boolean isSukses() {
		return sukses;
	}

	public Integer getLatencyMs() {
		return latencyMs;
	}

	public String getCorrelationId() {
		return correlationId;
	}

	public OffsetDateTime getWaktu() {
		return waktu;
	}
}
