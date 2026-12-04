package id.co.pgi.onekafalah.klaim.domain.klaim;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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
 * Klaim atas Sertifikat Kafalah (docs/01 §4 UC2). {@code hasilValidasi} = checklist K01–K06 (JSON) saat diajukan.
 * PDF SK dirender saat diminta (pod tidak menyimpan file), jadi {@code sk_pdf_path} tidak dipakai.
 */
@Entity
@Table(name = "klaim")
public class Klaim {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false, unique = true, length = 40)
	private String nomor;

	@Column(name = "nomor_sertifikat", nullable = false, length = 40)
	private String nomorSertifikat;

	@Column(nullable = false)
	private Short kolektibilitas;

	@Column(name = "hari_tunggakan", nullable = false)
	private Integer hariTunggakan;

	@Column(name = "tanggal_wanprestasi", nullable = false)
	private LocalDate tanggalWanprestasi;

	@Column(name = "outstanding_pokok", nullable = false, precision = 19, scale = 2)
	private BigDecimal outstandingPokok;

	@Column(name = "nilai_diajukan", nullable = false, precision = 19, scale = 2)
	private BigDecimal nilaiDiajukan;

	@Column(name = "nilai_disetujui", precision = 19, scale = 2)
	private BigDecimal nilaiDisetujui;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(name = "hasil_validasi", nullable = false, columnDefinition = "jsonb")
	private String hasilValidasi;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 25)
	private StatusKlaim status;

	@Column(name = "nomor_sk", length = 40)
	private String nomorSk;

	@Column(name = "sk_pdf_path", length = 300)
	private String skPdfPath;

	@Column(name = "process_instance_id", length = 64)
	private String processInstanceId;

	@Column(name = "dibuat_oleh", nullable = false, length = 60)
	private String dibuatOleh;

	@Column(name = "dibuat_pada", nullable = false)
	private OffsetDateTime dibuatPada;

	protected Klaim() {
	}

	public Klaim(String nomor, String nomorSertifikat, int kolektibilitas, int hariTunggakan,
			LocalDate tanggalWanprestasi, BigDecimal outstandingPokok, BigDecimal nilaiDiajukan,
			BigDecimal nilaiDisetujui, String hasilValidasi, boolean lulus, String dibuatOleh, OffsetDateTime dibuatPada) {
		this.nomor = nomor;
		this.nomorSertifikat = nomorSertifikat;
		this.kolektibilitas = (short) kolektibilitas;
		this.hariTunggakan = hariTunggakan;
		this.tanggalWanprestasi = tanggalWanprestasi;
		this.outstandingPokok = outstandingPokok;
		this.nilaiDiajukan = nilaiDiajukan;
		this.nilaiDisetujui = nilaiDisetujui;
		this.hasilValidasi = hasilValidasi;
		this.status = lulus ? StatusKlaim.MENUNGGU_PERSETUJUAN : StatusKlaim.DITOLAK_SISTEM;
		this.dibuatOleh = dibuatOleh;
		this.dibuatPada = dibuatPada;
	}

	public void mulaiProses(String processInstanceId) {
		this.processInstanceId = processInstanceId;
	}

	public void setujui(String nomorSk) {
		this.status = StatusKlaim.DISETUJUI;
		this.nomorSk = nomorSk;
	}

	public void tolak() {
		this.status = StatusKlaim.DITOLAK;
	}

	public Long getId() {
		return id;
	}

	public String getNomor() {
		return nomor;
	}

	public String getNomorSertifikat() {
		return nomorSertifikat;
	}

	public int getKolektibilitas() {
		return kolektibilitas;
	}

	public int getHariTunggakan() {
		return hariTunggakan;
	}

	public LocalDate getTanggalWanprestasi() {
		return tanggalWanprestasi;
	}

	public BigDecimal getOutstandingPokok() {
		return outstandingPokok;
	}

	public BigDecimal getNilaiDiajukan() {
		return nilaiDiajukan;
	}

	public BigDecimal getNilaiDisetujui() {
		return nilaiDisetujui;
	}

	public String getHasilValidasi() {
		return hasilValidasi;
	}

	public StatusKlaim getStatus() {
		return status;
	}

	public String getNomorSk() {
		return nomorSk;
	}

	public String getProcessInstanceId() {
		return processInstanceId;
	}

	public String getDibuatOleh() {
		return dibuatOleh;
	}

	public OffsetDateTime getDibuatPada() {
		return dibuatPada;
	}
}
