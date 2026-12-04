package id.co.pgi.onekafalah.sertifikatijk.domain.sertifikat;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Sertifikat Kafalah (docs/01 §4 UC1 langkah 7). Data adalah snapshot permohonan + PKS saat terbit; {@code klaimParams}
 * dipakai klaim-service lewat event {@code sertifikat.terbit}. PDF dirender saat diminta (pod tidak menyimpan file).
 */
@Entity
@Table(name = "sertifikat")
public class Sertifikat {

	public static final String STATUS_AKTIF = "AKTIF";
	public static final String IJK_LUNAS = "LUNAS";

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false, unique = true, length = 40)
	private String nomor;

	@Column(name = "tagihan_id", unique = true)
	private Long tagihanId;

	@Column(name = "permohonan_id", nullable = false)
	private Long permohonanId;

	@Column(name = "nomor_permohonan", nullable = false, length = 40)
	private String nomorPermohonan;

	@Column(name = "pks_id", nullable = false)
	private Long pksId;

	@Column(name = "pks_versi", nullable = false)
	private Integer pksVersi;

	@Column(name = "nomor_pks", length = 40)
	private String nomorPks;

	@Column(name = "nama_mitra", length = 120)
	private String namaMitra;

	@Column(name = "kode_cabang", nullable = false, length = 10)
	private String kodeCabang;

	@Column(name = "asal_data", nullable = false, length = 10)
	private String asalData;

	@Column(nullable = false, length = 16)
	private String nik;

	@Column(name = "nama_terjamin", nullable = false, length = 120)
	private String namaTerjamin;

	@Column(length = 40)
	private String cif;

	@Column(nullable = false, precision = 19, scale = 2)
	private BigDecimal plafond;

	@Column(nullable = false, precision = 5, scale = 4)
	private BigDecimal coverage;

	@Column(name = "nilai_penjaminan", nullable = false, precision = 19, scale = 2)
	private BigDecimal nilaiPenjaminan;

	@Column(name = "tenor_bulan", nullable = false)
	private Integer tenorBulan;

	@Column(name = "tanggal_mulai", nullable = false)
	private LocalDate tanggalMulai;

	@Column(name = "tanggal_akhir", nullable = false)
	private LocalDate tanggalAkhir;

	@Column(nullable = false, precision = 19, scale = 2)
	private BigDecimal ijk;

	@Column(name = "status_ijk", nullable = false, length = 15)
	private String statusIjk;

	@Column(nullable = false, length = 15)
	private String status;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(name = "klaim_params", nullable = false, columnDefinition = "jsonb")
	private String klaimParams;

	@Column(name = "diterbitkan_pada", nullable = false)
	private OffsetDateTime diterbitkanPada;

	protected Sertifikat() {
	}

	/** Data terjamin dan nilai penjaminan saat terbit. */
	public record Terjamin(String nik, String nama, String cif) {
	}

	/** Sertifikat baru: status {@code AKTIF}, IJK {@code LUNAS}. */
	public Sertifikat(String nomor, Long tagihanId, Long permohonanId, String nomorPermohonan, Long pksId,
			Integer pksVersi, String nomorPks, String namaMitra, String kodeCabang, String asalData, Terjamin terjamin,
			BigDecimal plafond, BigDecimal coverage, BigDecimal nilaiPenjaminan, Integer tenorBulan,
			LocalDate tanggalMulai, LocalDate tanggalAkhir, BigDecimal ijk, String klaimParams,
			OffsetDateTime diterbitkanPada) {
		this.nomor = nomor;
		this.tagihanId = tagihanId;
		this.permohonanId = permohonanId;
		this.nomorPermohonan = nomorPermohonan;
		this.pksId = pksId;
		this.pksVersi = pksVersi;
		this.nomorPks = nomorPks;
		this.namaMitra = namaMitra;
		this.kodeCabang = kodeCabang;
		this.asalData = asalData;
		this.nik = terjamin.nik();
		this.namaTerjamin = terjamin.nama();
		this.cif = terjamin.cif();
		this.plafond = plafond;
		this.coverage = coverage;
		this.nilaiPenjaminan = nilaiPenjaminan;
		this.tenorBulan = tenorBulan;
		this.tanggalMulai = tanggalMulai;
		this.tanggalAkhir = tanggalAkhir;
		this.ijk = ijk;
		this.statusIjk = IJK_LUNAS;
		this.status = STATUS_AKTIF;
		this.klaimParams = klaimParams;
		this.diterbitkanPada = diterbitkanPada;
	}

	public Long getId() {
		return id;
	}

	public String getNomor() {
		return nomor;
	}

	public Long getTagihanId() {
		return tagihanId;
	}

	public Long getPermohonanId() {
		return permohonanId;
	}

	public String getNomorPermohonan() {
		return nomorPermohonan;
	}

	public Long getPksId() {
		return pksId;
	}

	public Integer getPksVersi() {
		return pksVersi;
	}

	public String getNomorPks() {
		return nomorPks;
	}

	public String getNamaMitra() {
		return namaMitra;
	}

	public String getKodeCabang() {
		return kodeCabang;
	}

	public String getAsalData() {
		return asalData;
	}

	public String getNik() {
		return nik;
	}

	public String getNamaTerjamin() {
		return namaTerjamin;
	}

	public String getCif() {
		return cif;
	}

	public BigDecimal getPlafond() {
		return plafond;
	}

	public BigDecimal getCoverage() {
		return coverage;
	}

	public BigDecimal getNilaiPenjaminan() {
		return nilaiPenjaminan;
	}

	public Integer getTenorBulan() {
		return tenorBulan;
	}

	public LocalDate getTanggalMulai() {
		return tanggalMulai;
	}

	public LocalDate getTanggalAkhir() {
		return tanggalAkhir;
	}

	public BigDecimal getIjk() {
		return ijk;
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

	public OffsetDateTime getDiterbitkanPada() {
		return diterbitkanPada;
	}
}
