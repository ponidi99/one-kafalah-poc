package id.co.pgi.onekafalah.originasi.domain.permohonan;

import java.math.BigDecimal;

/** Fakta Drools: sisa kuota UCL PKS = uclKuota − total nilai penjaminan permohonan aktif (R04). */
public class SisaUcl {

	private final BigDecimal nilai;

	public SisaUcl(BigDecimal nilai) {
		this.nilai = nilai;
	}

	public BigDecimal getNilai() {
		return nilai;
	}
}
