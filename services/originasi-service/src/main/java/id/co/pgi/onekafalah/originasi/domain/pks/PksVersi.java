package id.co.pgi.onekafalah.originasi.domain.pks;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Versi parameter PKS yang sudah disetujui. Hanya satu {@code AKTIF} per PKS (index {@code ux_pks_versi_aktif}).
 * {@code params} disimpan sebagai JSON mentah; dibaca lewat {@link PksParams}.
 */
@Entity
@Table(name = "pks_versi")
public class PksVersi {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "pks_id", nullable = false)
	private Long pksId;

	@Column(nullable = false)
	private Integer versi;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(nullable = false, columnDefinition = "jsonb")
	private String params;

	@Column(name = "berlaku_mulai", nullable = false)
	private LocalDate berlakuMulai;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 15)
	private StatusVersi status;

	@Column(name = "dibuat_oleh", nullable = false, length = 60)
	private String dibuatOleh;

	@Column(name = "disetujui_oleh", length = 60)
	private String disetujuiOleh;

	@Column(name = "disetujui_pada")
	private OffsetDateTime disetujuiPada;

	@Column(length = 500)
	private String catatan;

	protected PksVersi() {
	}

	public static PksVersi aktifBaru(Long pksId, int versi, String paramsJson, LocalDate berlakuMulai,
			String dibuatOleh, String disetujuiOleh, OffsetDateTime disetujuiPada, String catatan) {
		PksVersi v = new PksVersi();
		v.pksId = pksId;
		v.versi = versi;
		v.params = paramsJson;
		v.berlakuMulai = berlakuMulai;
		v.status = StatusVersi.AKTIF;
		v.dibuatOleh = dibuatOleh;
		v.disetujuiOleh = disetujuiOleh;
		v.disetujuiPada = disetujuiPada;
		v.catatan = catatan;
		return v;
	}

	public Long getId() {
		return id;
	}

	public Long getPksId() {
		return pksId;
	}

	public Integer getVersi() {
		return versi;
	}

	public String getParams() {
		return params;
	}

	public LocalDate getBerlakuMulai() {
		return berlakuMulai;
	}

	public StatusVersi getStatus() {
		return status;
	}

	public String getDibuatOleh() {
		return dibuatOleh;
	}

	public String getDisetujuiOleh() {
		return disetujuiOleh;
	}

	public OffsetDateTime getDisetujuiPada() {
		return disetujuiPada;
	}

	public String getCatatan() {
		return catatan;
	}
}
