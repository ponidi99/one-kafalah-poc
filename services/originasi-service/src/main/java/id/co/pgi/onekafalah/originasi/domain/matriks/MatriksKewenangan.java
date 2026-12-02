package id.co.pgi.onekafalah.originasi.domain.matriks;

import id.co.pgi.onekafalah.originasi.domain.pks.StatusVersi;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;

/** Satu baris matriks kewenangan (docs/01 §6.2). Satu versi = sekumpulan baris per proses. */
@Entity
@Table(name = "matriks_kewenangan")
public class MatriksKewenangan {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false, length = 15)
	private String proses;

	@Column(nullable = false)
	private Integer versi;

	@Column(nullable = false)
	private Integer level;

	@Column(nullable = false, length = 40)
	private String jabatan;

	@Column(name = "nilai_min", nullable = false, precision = 19, scale = 2)
	private BigDecimal nilaiMin;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 15)
	private StatusVersi status;

	protected MatriksKewenangan() {
	}

	public MatriksKewenangan(String proses, int versi, int level, String jabatan, BigDecimal nilaiMin,
			StatusVersi status) {
		this.proses = proses;
		this.versi = versi;
		this.level = level;
		this.jabatan = jabatan;
		this.nilaiMin = nilaiMin;
		this.status = status;
	}

	public Long getId() {
		return id;
	}

	public String getProses() {
		return proses;
	}

	public Integer getVersi() {
		return versi;
	}

	public Integer getLevel() {
		return level;
	}

	public String getJabatan() {
		return jabatan;
	}

	public BigDecimal getNilaiMin() {
		return nilaiMin;
	}

	public StatusVersi getStatus() {
		return status;
	}

	public LevelKewenangan toLevel() {
		return new LevelKewenangan(level, jabatan, nilaiMin);
	}
}
