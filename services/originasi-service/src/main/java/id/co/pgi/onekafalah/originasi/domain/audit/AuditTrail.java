package id.co.pgi.onekafalah.originasi.domain.audit;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Jejak audit setiap perubahan konfigurasi atau keputusan: siapa, kapan, sebelum/sesudah (JSON). */
@Entity
@Table(name = "audit_trail")
public class AuditTrail {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false, length = 40)
	private String entitas;

	@Column(name = "entitas_id", nullable = false, length = 60)
	private String entitasId;

	@Column(nullable = false, length = 40)
	private String aksi;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(columnDefinition = "jsonb")
	private String sebelum;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(columnDefinition = "jsonb")
	private String sesudah;

	@Column(nullable = false, length = 60)
	private String pengguna;

	@Column(name = "correlation_id", length = 64)
	private String correlationId;

	@Column(nullable = false)
	private OffsetDateTime waktu;

	protected AuditTrail() {
	}

	public AuditTrail(String entitas, String entitasId, String aksi, String sebelum, String sesudah, String pengguna,
			String correlationId, OffsetDateTime waktu) {
		this.entitas = entitas;
		this.entitasId = entitasId;
		this.aksi = aksi;
		this.sebelum = sebelum;
		this.sesudah = sesudah;
		this.pengguna = pengguna;
		this.correlationId = correlationId;
		this.waktu = waktu;
	}

	public Long getId() {
		return id;
	}

	public String getEntitas() {
		return entitas;
	}

	public String getEntitasId() {
		return entitasId;
	}

	public String getAksi() {
		return aksi;
	}

	public String getSebelum() {
		return sebelum;
	}

	public String getSesudah() {
		return sesudah;
	}

	public String getPengguna() {
		return pengguna;
	}

	public String getCorrelationId() {
		return correlationId;
	}

	public OffsetDateTime getWaktu() {
		return waktu;
	}
}
