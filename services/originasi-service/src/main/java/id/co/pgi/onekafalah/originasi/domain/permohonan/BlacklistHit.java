package id.co.pgi.onekafalah.originasi.domain.permohonan;

import java.math.BigDecimal;

/** Fakta Drools: NIK terjamin ada di {@code blacklist_shs} (R05). Hanya di-insert bila ada. */
public class BlacklistHit {

	private final String nik;
	private final BigDecimal saldoShs;

	public BlacklistHit(String nik, BigDecimal saldoShs) {
		this.nik = nik;
		this.saldoShs = saldoShs;
	}

	public String getNik() {
		return nik;
	}

	public BigDecimal getSaldoShs() {
		return saldoShs;
	}
}
