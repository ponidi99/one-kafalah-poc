package id.co.pgi.onekafalah.originasi.domain.koneksi;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Snapshot versi koneksi yang digantikan saat approve (versi lama tetap tersimpan, docs/01 §6.3). */
@Entity
@Table(name = "connection_registry_riwayat")
public class KoneksiRiwayat {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false, length = 30)
	private String kode;

	@Column(nullable = false)
	private Integer versi;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(nullable = false, columnDefinition = "jsonb")
	private String snapshot;

	@Column(name = "dicatat_pada", nullable = false)
	private OffsetDateTime dicatatPada;

	protected KoneksiRiwayat() {
	}

	public KoneksiRiwayat(String kode, int versi, String snapshotJson, OffsetDateTime dicatatPada) {
		this.kode = kode;
		this.versi = versi;
		this.snapshot = snapshotJson;
		this.dicatatPada = dicatatPada;
	}

	public Long getId() {
		return id;
	}

	public String getKode() {
		return kode;
	}

	public Integer getVersi() {
		return versi;
	}

	public String getSnapshot() {
		return snapshot;
	}
}
