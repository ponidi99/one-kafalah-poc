package id.co.pgi.onekafalah.originasi.domain.pks;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Produk penjaminan – hanya dibaca di modul konfigurasi. */
@Entity
@Table(name = "produk")
public class Produk {

	@Id
	private Long id;

	@Column(nullable = false, length = 20)
	private String kode;

	@Column(nullable = false, length = 120)
	private String nama;

	@Column(nullable = false, length = 10)
	private String tipe;

	protected Produk() {
	}

	public Produk(Long id, String kode, String nama, String tipe) {
		this.id = id;
		this.kode = kode;
		this.nama = nama;
		this.tipe = tipe;
	}

	public Long getId() {
		return id;
	}

	public String getKode() {
		return kode;
	}

	public String getNama() {
		return nama;
	}

	public String getTipe() {
		return tipe;
	}
}
