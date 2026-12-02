package id.co.pgi.onekafalah.originasi.domain.permohonan;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;

/** NIK dengan Saldo Hak Subrogasi belum lunas (R05). */
@Entity
@Table(name = "blacklist_shs")
public class BlacklistShs {

	@Id
	@Column(length = 16)
	private String nik;

	@Column(nullable = false, length = 120)
	private String nama;

	@Column(name = "saldo_shs", nullable = false, precision = 19, scale = 2)
	private BigDecimal saldoShs;

	@Column(length = 200)
	private String keterangan;

	protected BlacklistShs() {
	}

	public String getNik() {
		return nik;
	}

	public String getNama() {
		return nama;
	}

	public BigDecimal getSaldoShs() {
		return saldoShs;
	}

	public String getKeterangan() {
		return keterangan;
	}
}
