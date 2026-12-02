package id.co.pgi.onekafalah.originasi.domain.konfigurasi;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Draft perubahan konfigurasi untuk maker-checker (docs/01 §6.1). Siklus: DRAFT → MENUNGGU_PERSETUJUAN →
 * DISETUJUI | DITOLAK. Kolom JSON disimpan sebagai string JSON (dikonversi dengan JsonMapper di layer app).
 */
@Entity
@Table(name = "konfigurasi_draft")
public class KonfigurasiDraft {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 15)
	private TipeKonfigurasi tipe;

	@Column(nullable = false, length = 40)
	private String referensi;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(nullable = false, columnDefinition = "jsonb")
	private String payload;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(columnDefinition = "jsonb")
	private String sebelum;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 25)
	private StatusDraft status;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(name = "hasil_uji", columnDefinition = "jsonb")
	private String hasilUji;

	@Column(name = "dibuat_oleh", nullable = false, length = 60)
	private String dibuatOleh;

	@Column(name = "dibuat_pada", nullable = false)
	private OffsetDateTime dibuatPada;

	@Column(name = "diputus_oleh", length = 60)
	private String diputusOleh;

	@Column(name = "diputus_pada")
	private OffsetDateTime diputusPada;

	@Column(length = 500)
	private String catatan;

	protected KonfigurasiDraft() {
	}

	public static KonfigurasiDraft baru(TipeKonfigurasi tipe, String referensi, String payloadJson, String sebelumJson,
			String dibuatOleh, String catatan, OffsetDateTime waktu) {
		KonfigurasiDraft d = new KonfigurasiDraft();
		d.tipe = tipe;
		d.referensi = referensi;
		d.payload = payloadJson;
		d.sebelum = sebelumJson;
		d.status = StatusDraft.DRAFT;
		d.dibuatOleh = dibuatOleh;
		d.dibuatPada = waktu;
		d.catatan = catatan;
		return d;
	}

	public void submit() {
		status = StatusDraft.MENUNGGU_PERSETUJUAN;
	}

	public void setujui(String oleh, OffsetDateTime waktu) {
		status = StatusDraft.DISETUJUI;
		diputusOleh = oleh;
		diputusPada = waktu;
	}

	public void tolak(String oleh, OffsetDateTime waktu, String alasan) {
		status = StatusDraft.DITOLAK;
		diputusOleh = oleh;
		diputusPada = waktu;
		if (alasan != null && !alasan.isBlank()) {
			catatan = alasan.length() > 500 ? alasan.substring(0, 500) : alasan;
		}
	}

	public Long getId() {
		return id;
	}

	public TipeKonfigurasi getTipe() {
		return tipe;
	}

	public String getReferensi() {
		return referensi;
	}

	public String getPayload() {
		return payload;
	}

	public String getSebelum() {
		return sebelum;
	}

	public StatusDraft getStatus() {
		return status;
	}

	public String getHasilUji() {
		return hasilUji;
	}

	public void setHasilUji(String hasilUji) {
		this.hasilUji = hasilUji;
	}

	public String getDibuatOleh() {
		return dibuatOleh;
	}

	public OffsetDateTime getDibuatPada() {
		return dibuatPada;
	}

	public String getDiputusOleh() {
		return diputusOleh;
	}

	public OffsetDateTime getDiputusPada() {
		return diputusPada;
	}

	public String getCatatan() {
		return catatan;
	}
}
