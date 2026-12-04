package id.co.pgi.onekafalah.klaim.domain.persetujuan;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;

/** Satu keputusan level persetujuan klaim (riwayat). */
@Entity
@Table(name = "persetujuan_klaim")
public class PersetujuanKlaim {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "klaim_id", nullable = false)
	private Long klaimId;

	@Column(nullable = false)
	private Integer level;

	@Column(nullable = false, length = 40)
	private String jabatan;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 10)
	private Keputusan keputusan;

	@Column(length = 500)
	private String catatan;

	@Column(name = "diputus_oleh", nullable = false, length = 60)
	private String diputusOleh;

	@Column(name = "diputus_pada", nullable = false)
	private OffsetDateTime diputusPada;

	protected PersetujuanKlaim() {
	}

	public PersetujuanKlaim(Long klaimId, Integer level, String jabatan, Keputusan keputusan, String catatan,
			String diputusOleh, OffsetDateTime diputusPada) {
		this.klaimId = klaimId;
		this.level = level;
		this.jabatan = jabatan;
		this.keputusan = keputusan;
		this.catatan = catatan;
		this.diputusOleh = diputusOleh;
		this.diputusPada = diputusPada;
	}

	public Long getKlaimId() {
		return klaimId;
	}

	public Integer getLevel() {
		return level;
	}

	public String getJabatan() {
		return jabatan;
	}

	public Keputusan getKeputusan() {
		return keputusan;
	}

	public String getCatatan() {
		return catatan;
	}

	public String getDiputusOleh() {
		return diputusOleh;
	}

	public OffsetDateTime getDiputusPada() {
		return diputusPada;
	}
}
