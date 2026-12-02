package id.co.pgi.onekafalah.originasi.domain.pks;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Mitra (bank/BPRS/LKS) – hanya dibaca di modul konfigurasi. */
@Entity
@Table(name = "mitra")
public class Mitra {

	@Id
	private Long id;

	@Column(nullable = false, length = 20)
	private String kode;

	@Column(nullable = false, length = 120)
	private String nama;

	@Column(nullable = false, length = 30)
	private String jenis;

	protected Mitra() {
	}

	public Mitra(Long id, String kode, String nama, String jenis) {
		this.id = id;
		this.kode = kode;
		this.nama = nama;
		this.jenis = jenis;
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

	public String getJenis() {
		return jenis;
	}
}
