package id.co.pgi.onekafalah.originasi.domain.koneksi;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;

/**
 * Koneksi aktif di Connection Registry (docs/01 §6.3). Satu baris per kode; {@code secretRef} = nama env var, bukan
 * password.
 */
@Entity
@Table(name = "connection_registry")
public class Koneksi {

	@Id
	@Column(length = 30)
	private String kode;

	@Column(nullable = false, length = 120)
	private String nama;

	@Column(nullable = false, length = 15)
	private String tipe;

	@Column(nullable = false, length = 300)
	private String url;

	@Column(length = 80)
	private String username;

	@Column(name = "secret_ref", length = 80)
	private String secretRef;

	@Column(name = "timeout_ms", nullable = false)
	private Integer timeoutMs;

	@Column(nullable = false)
	private Integer retry;

	@Column(nullable = false)
	private Integer versi;

	@Column(name = "diubah_oleh", length = 60)
	private String diubahOleh;

	@Column(name = "diubah_pada", nullable = false)
	private OffsetDateTime diubahPada;

	protected Koneksi() {
	}

	/** Terapkan draft yang disetujui: versi naik satu. Nama dan tipe tidak berubah lewat draft. */
	public void terapkan(KoneksiAktif baru, String oleh, OffsetDateTime waktu) {
		url = baru.url();
		username = baru.username();
		secretRef = baru.secretRef();
		timeoutMs = baru.timeoutMs();
		retry = baru.retry();
		versi = versi + 1;
		diubahOleh = oleh;
		diubahPada = waktu;
	}

	public String getKode() {
		return kode;
	}

	public String getNama() {
		return nama;
	}

	public String getTipe() {
		return tipe;
	}

	public String getUrl() {
		return url;
	}

	public String getUsername() {
		return username;
	}

	public String getSecretRef() {
		return secretRef;
	}

	public Integer getTimeoutMs() {
		return timeoutMs;
	}

	public Integer getRetry() {
		return retry;
	}

	public Integer getVersi() {
		return versi;
	}

	public String getDiubahOleh() {
		return diubahOleh;
	}

	public OffsetDateTime getDiubahPada() {
		return diubahPada;
	}
}
