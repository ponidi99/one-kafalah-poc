package id.co.pgi.onekafalah.originasi.domain.permohonan;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Fakta Drools {@code Permohonan}: data permohonan + masa berlaku PKS yang dipakai R01. */
public class PermohonanFakta {

	private final String nik;
	private final BigDecimal plafond;
	private final int tenorBulan;
	private final BigDecimal nilaiPenjaminan;
	private final LocalDate tanggalAkad;
	private final boolean pksAktif;
	private final LocalDate pksTanggalAwal;
	private final LocalDate pksTanggalAkhir;

	public PermohonanFakta(String nik, BigDecimal plafond, int tenorBulan, BigDecimal nilaiPenjaminan,
			LocalDate tanggalAkad, boolean pksAktif, LocalDate pksTanggalAwal, LocalDate pksTanggalAkhir) {
		this.nik = nik;
		this.plafond = plafond;
		this.tenorBulan = tenorBulan;
		this.nilaiPenjaminan = nilaiPenjaminan;
		this.tanggalAkad = tanggalAkad;
		this.pksAktif = pksAktif;
		this.pksTanggalAwal = pksTanggalAwal;
		this.pksTanggalAkhir = pksTanggalAkhir;
	}

	public String getNik() {
		return nik;
	}

	public BigDecimal getPlafond() {
		return plafond;
	}

	public int getTenorBulan() {
		return tenorBulan;
	}

	public BigDecimal getNilaiPenjaminan() {
		return nilaiPenjaminan;
	}

	public LocalDate getTanggalAkad() {
		return tanggalAkad;
	}

	public boolean isPksAktif() {
		return pksAktif;
	}

	public LocalDate getPksTanggalAwal() {
		return pksTanggalAwal;
	}

	public LocalDate getPksTanggalAkhir() {
		return pksTanggalAkhir;
	}
}
