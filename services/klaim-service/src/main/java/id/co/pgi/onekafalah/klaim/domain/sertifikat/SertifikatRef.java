package id.co.pgi.onekafalah.klaim.domain.sertifikat;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Read model lokal Sertifikat Kafalah, diisi dari event {@code sertifikat.terbit} (dan seed sertifikat migrasi).
 * {@code klaimParams} = snapshot parameter klaim PKS versi saat sertifikat terbit (JSON).
 */
@Entity
@Table(name = "sertifikat_ref")
public class SertifikatRef {

	public static final String AKTIF = "AKTIF";
	public static final String KLAIM = "KLAIM";

	@Id
	@Column(length = 40)
	private String nomor;

	@Column(nullable = false, length = 16)
	private String nik;

	@Column(name = "nama_terjamin", nullable = false, length = 120)
	private String namaTerjamin;

	@Column(name = "kode_cabang", nullable = false, length = 10)
	private String kodeCabang;

	@Column(name = "asal_data", nullable = false, length = 10)
	private String asalData;

	@Column(name = "nilai_penjaminan", nullable = false, precision = 19, scale = 2)
	private BigDecimal nilaiPenjaminan;

	@Column(nullable = false, precision = 5, scale = 4)
	private BigDecimal coverage;

	@Column(name = "tanggal_mulai", nullable = false)
	private LocalDate tanggalMulai;

	@Column(name = "tanggal_akhir", nullable = false)
	private LocalDate tanggalAkhir;

	@Column(name = "status_ijk", nullable = false, length = 15)
	private String statusIjk;

	@Column(nullable = false, length = 15)
	private String status;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(name = "klaim_params", nullable = false, columnDefinition = "jsonb")
	private String klaimParams;

	@Column(name = "diperbarui_pada", nullable = false)
	private OffsetDateTime diperbaruiPada;

	protected SertifikatRef() {
	}

	public SertifikatRef(String nomor, String nik, String namaTerjamin, String kodeCabang, String asalData,
			BigDecimal nilaiPenjaminan, BigDecimal coverage, LocalDate tanggalMulai, LocalDate tanggalAkhir,
			String statusIjk, String klaimParams, OffsetDateTime diperbaruiPada) {
		this.nomor = nomor;
		this.nik = nik;
		this.namaTerjamin = namaTerjamin;
		this.kodeCabang = kodeCabang;
		this.asalData = asalData;
		this.nilaiPenjaminan = nilaiPenjaminan;
		this.coverage = coverage;
		this.tanggalMulai = tanggalMulai;
		this.tanggalAkhir = tanggalAkhir;
		this.statusIjk = statusIjk;
		this.status = AKTIF;
		this.klaimParams = klaimParams;
		this.diperbaruiPada = diperbaruiPada;
	}

	/** Klaim disetujui → sertifikat tidak bisa diklaim lagi (K01 gagal). */
	public void tandaiKlaim(OffsetDateTime waktu) {
		this.status = KLAIM;
		this.diperbaruiPada = waktu;
	}

	public String getNomor() {
		return nomor;
	}

	public String getNik() {
		return nik;
	}

	public String getNamaTerjamin() {
		return namaTerjamin;
	}

	public String getKodeCabang() {
		return kodeCabang;
	}

	public String getAsalData() {
		return asalData;
	}

	public BigDecimal getNilaiPenjaminan() {
		return nilaiPenjaminan;
	}

	public BigDecimal getCoverage() {
		return coverage;
	}

	public LocalDate getTanggalMulai() {
		return tanggalMulai;
	}

	public LocalDate getTanggalAkhir() {
		return tanggalAkhir;
	}

	public String getStatusIjk() {
		return statusIjk;
	}

	public String getStatus() {
		return status;
	}

	public String getKlaimParams() {
		return klaimParams;
	}

	public OffsetDateTime getDiperbaruiPada() {
		return diperbaruiPada;
	}
}
