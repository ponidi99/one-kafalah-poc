package id.co.pgi.onekafalah.sertifikatijk.domain.tagihan;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Tagihan IJK atas permohonan yang disetujui (docs/01 §4 UC1 langkah 6–7). Satu tagihan per permohonan. */
@Entity
@Table(name = "tagihan_ijk")
public class TagihanIjk {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "permohonan_id", nullable = false, unique = true)
	private Long permohonanId;

	@Column(name = "nomor_permohonan", nullable = false, length = 40)
	private String nomorPermohonan;

	@Column(nullable = false, length = 16)
	private String nik;

	@Column(name = "nama_terjamin", nullable = false, length = 120)
	private String namaTerjamin;

	@Column(name = "jumlah_ijk", nullable = false, precision = 19, scale = 2)
	private BigDecimal jumlahIjk;

	@Column(name = "biaya_meterai", nullable = false, precision = 19, scale = 2)
	private BigDecimal biayaMeterai;

	@Column(name = "biaya_administrasi", nullable = false, precision = 19, scale = 2)
	private BigDecimal biayaAdministrasi;

	@Column(name = "total_tagihan", nullable = false, precision = 19, scale = 2)
	private BigDecimal totalTagihan;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 15)
	private StatusTagihan status;

	@Column(name = "referensi_bayar", length = 60)
	private String referensiBayar;

	@Column(name = "dibayar_pada")
	private OffsetDateTime dibayarPada;

	/** Snapshot {@code data} event penjaminan.disetujui (dipakai penerbitan sertifikat). */
	@JdbcTypeCode(SqlTypes.JSON)
	@Column(name = "data_permohonan", nullable = false, columnDefinition = "jsonb")
	private String dataPermohonan;

	@Column(name = "dibuat_pada", nullable = false)
	private OffsetDateTime dibuatPada;

	protected TagihanIjk() {
	}

	/** Tagihan baru {@code BELUM_BAYAR}; total = IJK + meterai + administrasi (= service charge). */
	public TagihanIjk(Long permohonanId, String nomorPermohonan, String nik, String namaTerjamin, BigDecimal jumlahIjk,
			BigDecimal biayaMeterai, BigDecimal biayaAdministrasi, String dataPermohonan, OffsetDateTime dibuatPada) {
		this.permohonanId = permohonanId;
		this.nomorPermohonan = nomorPermohonan;
		this.nik = nik;
		this.namaTerjamin = namaTerjamin;
		this.jumlahIjk = jumlahIjk;
		this.biayaMeterai = biayaMeterai;
		this.biayaAdministrasi = biayaAdministrasi;
		this.totalTagihan = jumlahIjk.add(biayaMeterai).add(biayaAdministrasi);
		this.status = StatusTagihan.BELUM_BAYAR;
		this.dataPermohonan = dataPermohonan;
		this.dibuatPada = dibuatPada;
	}

	/** @throws IllegalStateException bila sudah LUNAS */
	public void lunasi(String referensiBayar, OffsetDateTime waktu) {
		if (status == StatusTagihan.LUNAS) {
			throw new IllegalStateException("Tagihan " + id + " sudah LUNAS");
		}
		this.status = StatusTagihan.LUNAS;
		this.referensiBayar = referensiBayar;
		this.dibayarPada = waktu;
	}

	public Long getId() {
		return id;
	}

	public Long getPermohonanId() {
		return permohonanId;
	}

	public String getNomorPermohonan() {
		return nomorPermohonan;
	}

	public String getNik() {
		return nik;
	}

	public String getNamaTerjamin() {
		return namaTerjamin;
	}

	public BigDecimal getJumlahIjk() {
		return jumlahIjk;
	}

	public BigDecimal getBiayaMeterai() {
		return biayaMeterai;
	}

	public BigDecimal getBiayaAdministrasi() {
		return biayaAdministrasi;
	}

	public BigDecimal getTotalTagihan() {
		return totalTagihan;
	}

	public StatusTagihan getStatus() {
		return status;
	}

	public String getReferensiBayar() {
		return referensiBayar;
	}

	public OffsetDateTime getDibayarPada() {
		return dibayarPada;
	}

	public String getDataPermohonan() {
		return dataPermohonan;
	}

	public OffsetDateTime getDibuatPada() {
		return dibuatPada;
	}
}
