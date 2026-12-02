package id.co.pgi.onekafalah.originasi.domain.pks;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDate;

/** Perjanjian Kerja Sama dengan mitra. Parameter berversi ada di {@link PksVersi}. */
@Entity
@Table(name = "pks")
public class Pks {

	@Id
	private Long id;

	@Column(name = "nomor_pks", nullable = false, length = 40)
	private String nomorPks;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "mitra_id")
	private Mitra mitra;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "produk_id")
	private Produk produk;

	@Column(name = "tanggal_awal", nullable = false)
	private LocalDate tanggalAwal;

	@Column(name = "tanggal_akhir", nullable = false)
	private LocalDate tanggalAkhir;

	@Column(nullable = false)
	private boolean aktif;

	protected Pks() {
	}

	public Pks(Long id, String nomorPks, Mitra mitra, Produk produk, LocalDate tanggalAwal, LocalDate tanggalAkhir) {
		this.id = id;
		this.nomorPks = nomorPks;
		this.mitra = mitra;
		this.produk = produk;
		this.tanggalAwal = tanggalAwal;
		this.tanggalAkhir = tanggalAkhir;
		this.aktif = true;
	}

	public Long getId() {
		return id;
	}

	public String getNomorPks() {
		return nomorPks;
	}

	public Mitra getMitra() {
		return mitra;
	}

	public Produk getProduk() {
		return produk;
	}

	public LocalDate getTanggalAwal() {
		return tanggalAwal;
	}

	public LocalDate getTanggalAkhir() {
		return tanggalAkhir;
	}

	public boolean isAktif() {
		return aktif;
	}
}
