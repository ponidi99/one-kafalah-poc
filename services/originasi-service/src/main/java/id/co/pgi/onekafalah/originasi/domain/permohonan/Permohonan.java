package id.co.pgi.onekafalah.originasi.domain.permohonan;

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

/** Permohonan penjaminan (UC1). Menyimpan {@code pks_versi_id} = snapshot parameter yang dipakai. */
@Entity
@Table(name = "permohonan")
public class Permohonan {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false, length = 40, unique = true)
	private String nomor;

	@Column(name = "pks_id", nullable = false)
	private Long pksId;

	@Column(name = "pks_versi_id", nullable = false)
	private Long pksVersiId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 10)
	private Kanal kanal;

	@Column(length = 5)
	private String jenis;

	@Column(name = "kode_cabang", nullable = false, length = 10)
	private String kodeCabang;

	@Enumerated(EnumType.STRING)
	@Column(name = "asal_data", nullable = false, length = 10)
	private AsalData asalData;

	@Column(nullable = false, length = 16)
	private String nik;

	@Column(name = "nama_terjamin", nullable = false, length = 120)
	private String namaTerjamin;

	@Column(length = 40)
	private String cif;

	@Column(name = "cif_sumber", length = 20)
	private String cifSumber;

	@Column(nullable = false, precision = 19, scale = 2)
	private BigDecimal plafond;

	@Column(name = "tenor_bulan", nullable = false)
	private Integer tenorBulan;

	@Column(name = "margin_per_tahun", precision = 9, scale = 6)
	private BigDecimal marginPerTahun;

	@Column(name = "tanggal_akad", nullable = false)
	private LocalDate tanggalAkad;

	@Column(name = "nilai_penjaminan", precision = 19, scale = 2)
	private BigDecimal nilaiPenjaminan;

	@Column(precision = 19, scale = 2)
	private BigDecimal ijk;

	@Column(name = "biaya_meterai", precision = 19, scale = 2)
	private BigDecimal biayaMeterai;

	@Column(name = "biaya_administrasi", precision = 19, scale = 2)
	private BigDecimal biayaAdministrasi;

	@Column(name = "service_charge", precision = 19, scale = 2)
	private BigDecimal serviceCharge;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(name = "hasil_rules", columnDefinition = "jsonb")
	private String hasilRules;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 25)
	private StatusPermohonan status;

	@Column(name = "process_instance_id", length = 64)
	private String processInstanceId;

	@Column(name = "dibuat_oleh", nullable = false, length = 60)
	private String dibuatOleh;

	@Column(name = "dibuat_pada", nullable = false)
	private OffsetDateTime dibuatPada;

	@Column(name = "diperbarui_pada", nullable = false)
	private OffsetDateTime diperbaruiPada;

	protected Permohonan() {
	}

	/** Data masukan dan hasil hitung/rules saat submit. */
	public record Data(String nomor, Long pksId, Long pksVersiId, Kanal kanal, String jenis, String kodeCabang,
			AsalData asalData, String nik, String namaTerjamin, String cif, String cifSumber, BigDecimal plafond,
			int tenorBulan, BigDecimal marginPerTahun, LocalDate tanggalAkad, BigDecimal nilaiPenjaminan, BigDecimal ijk,
			BigDecimal biayaMeterai, BigDecimal biayaAdministrasi, BigDecimal serviceCharge, String hasilRulesJson,
			StatusPermohonan status, String dibuatOleh, OffsetDateTime waktu) {
	}

	public static Permohonan baru(Data d) {
		Permohonan p = new Permohonan();
		p.nomor = d.nomor();
		p.pksId = d.pksId();
		p.pksVersiId = d.pksVersiId();
		p.kanal = d.kanal();
		p.jenis = d.jenis();
		p.kodeCabang = d.kodeCabang();
		p.asalData = d.asalData();
		p.nik = d.nik();
		p.namaTerjamin = d.namaTerjamin();
		p.cif = d.cif();
		p.cifSumber = d.cifSumber();
		p.plafond = d.plafond();
		p.tenorBulan = d.tenorBulan();
		p.marginPerTahun = d.marginPerTahun();
		p.tanggalAkad = d.tanggalAkad();
		p.nilaiPenjaminan = d.nilaiPenjaminan();
		p.ijk = d.ijk();
		p.biayaMeterai = d.biayaMeterai();
		p.biayaAdministrasi = d.biayaAdministrasi();
		p.serviceCharge = d.serviceCharge();
		p.hasilRules = d.hasilRulesJson();
		p.status = d.status();
		p.dibuatOleh = d.dibuatOleh();
		p.dibuatPada = d.waktu();
		p.diperbaruiPada = d.waktu();
		return p;
	}

	/** CBC: proses Flowable persetujuanPenjaminan sudah dimulai. */
	public void mulaiPersetujuan(String processInstanceId, OffsetDateTime waktu) {
		this.processInstanceId = processInstanceId;
		this.diperbaruiPada = waktu;
	}

	/** Hasil akhir persetujuan berjenjang: hanya dari MENUNGGU_PERSETUJUAN ke DISETUJUI atau DITOLAK. */
	public void putuskan(StatusPermohonan hasil, OffsetDateTime waktu) {
		if (status != StatusPermohonan.MENUNGGU_PERSETUJUAN) {
			throw new IllegalStateException("Permohonan " + nomor + " berstatus " + status + ", bukan MENUNGGU_PERSETUJUAN.");
		}
		if (hasil != StatusPermohonan.DISETUJUI && hasil != StatusPermohonan.DITOLAK) {
			throw new IllegalArgumentException("Hasil persetujuan harus DISETUJUI atau DITOLAK: " + hasil);
		}
		this.status = hasil;
		this.diperbaruiPada = waktu;
	}

	public Long getId() { return id; }
	public String getNomor() { return nomor; }
	public Long getPksId() { return pksId; }
	public Long getPksVersiId() { return pksVersiId; }
	public Kanal getKanal() { return kanal; }
	public String getJenis() { return jenis; }
	public String getKodeCabang() { return kodeCabang; }
	public AsalData getAsalData() { return asalData; }
	public String getNik() { return nik; }
	public String getNamaTerjamin() { return namaTerjamin; }
	public String getCif() { return cif; }
	public String getCifSumber() { return cifSumber; }
	public BigDecimal getPlafond() { return plafond; }
	public Integer getTenorBulan() { return tenorBulan; }
	public BigDecimal getMarginPerTahun() { return marginPerTahun; }
	public LocalDate getTanggalAkad() { return tanggalAkad; }
	public BigDecimal getNilaiPenjaminan() { return nilaiPenjaminan; }
	public BigDecimal getIjk() { return ijk; }
	public BigDecimal getBiayaMeterai() { return biayaMeterai; }
	public BigDecimal getBiayaAdministrasi() { return biayaAdministrasi; }
	public BigDecimal getServiceCharge() { return serviceCharge; }
	public String getHasilRules() { return hasilRules; }
	public StatusPermohonan getStatus() { return status; }
	public String getProcessInstanceId() { return processInstanceId; }
	public String getDibuatOleh() { return dibuatOleh; }
	public OffsetDateTime getDibuatPada() { return dibuatPada; }
	public OffsetDateTime getDiperbaruiPada() { return diperbaruiPada; }
}
