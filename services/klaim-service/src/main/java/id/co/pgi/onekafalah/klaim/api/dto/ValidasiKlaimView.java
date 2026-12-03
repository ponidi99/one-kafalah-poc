package id.co.pgi.onekafalah.klaim.api.dto;

import id.co.pgi.onekafalah.klaim.domain.klaim.HasilRule;
import id.co.pgi.onekafalah.klaim.domain.klaim.KeputusanKlaim;
import java.math.BigDecimal;
import java.util.List;

/** Respons {@code POST /api/klaim/validasi}: {@code {lulus, nilaiDisetujui, checklist}} (docs/02 §5). */
public record ValidasiKlaimView(boolean lulus, BigDecimal nilaiDisetujui, List<HasilRule> checklist) {

	public static ValidasiKlaimView dari(KeputusanKlaim k) {
		return new ValidasiKlaimView(k.isLulus(), k.getNilaiDisetujui(), k.getChecklist());
	}
}
