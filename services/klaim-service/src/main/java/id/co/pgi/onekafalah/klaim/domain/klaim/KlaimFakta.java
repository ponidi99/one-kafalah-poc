package id.co.pgi.onekafalah.klaim.domain.klaim;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * Fakta Drools untuk validasi klaim: data pengajuan + data sertifikat (read model). {@code batasNilaiKlaim} =
 * min(outstandingPokok × coverage, nilaiPenjaminan), dibulatkan HALF_UP ke rupiah (hasil akhir).
 */
public class KlaimFakta {

	private final String statusSertifikat;
	private final String statusIjk;
	private final int kolektibilitas;
	private final int hariTunggakan;
	private final LocalDate tanggalWanprestasi;
	private final LocalDate tanggalPengajuan;
	private final BigDecimal outstandingPokok;
	private final BigDecimal nilaiDiajukan;
	private final BigDecimal coverage;
	private final BigDecimal nilaiPenjaminan;

	public KlaimFakta(String statusSertifikat, String statusIjk, int kolektibilitas, int hariTunggakan,
			LocalDate tanggalWanprestasi, LocalDate tanggalPengajuan, BigDecimal outstandingPokok,
			BigDecimal nilaiDiajukan, BigDecimal coverage, BigDecimal nilaiPenjaminan) {
		this.statusSertifikat = statusSertifikat;
		this.statusIjk = statusIjk;
		this.kolektibilitas = kolektibilitas;
		this.hariTunggakan = hariTunggakan;
		this.tanggalWanprestasi = tanggalWanprestasi;
		this.tanggalPengajuan = tanggalPengajuan;
		this.outstandingPokok = outstandingPokok;
		this.nilaiDiajukan = nilaiDiajukan;
		this.coverage = coverage;
		this.nilaiPenjaminan = nilaiPenjaminan;
	}

	public BigDecimal getBatasNilaiKlaim() {
		return outstandingPokok.multiply(coverage).min(nilaiPenjaminan).setScale(0, RoundingMode.HALF_UP);
	}

	/** Hari sejak wanprestasi sampai tanggal pengajuan (K05). */
	public long getHariSejakWanprestasi() {
		return ChronoUnit.DAYS.between(tanggalWanprestasi, tanggalPengajuan);
	}

	public String getStatusSertifikat() {
		return statusSertifikat;
	}

	public String getStatusIjk() {
		return statusIjk;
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

	public LocalDate getTanggalPengajuan() {
		return tanggalPengajuan;
	}

	public BigDecimal getOutstandingPokok() {
		return outstandingPokok;
	}

	public BigDecimal getNilaiDiajukan() {
		return nilaiDiajukan;
	}

	public BigDecimal getCoverage() {
		return coverage;
	}

	public BigDecimal getNilaiPenjaminan() {
		return nilaiPenjaminan;
	}
}
