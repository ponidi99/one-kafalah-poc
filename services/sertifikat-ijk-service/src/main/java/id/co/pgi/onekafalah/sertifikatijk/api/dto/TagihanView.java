package id.co.pgi.onekafalah.sertifikatijk.api.dto;

import id.co.pgi.onekafalah.sertifikatijk.domain.tagihan.StatusTagihan;
import id.co.pgi.onekafalah.sertifikatijk.domain.tagihan.TagihanIjk;
import java.math.BigDecimal;
import java.time.OffsetDateTime;

/** Item {@code GET /api/tagihan-ijk} (field minimal docs/02 §5 + rincian). */
public record TagihanView(Long id, Long permohonanId, String nomorPermohonan, String nik, String namaTerjamin,
		BigDecimal jumlahIjk, BigDecimal biayaMeterai, BigDecimal biayaAdministrasi, BigDecimal totalTagihan,
		StatusTagihan status, String referensiBayar, OffsetDateTime dibayarPada, OffsetDateTime dibuatPada) {

	public static TagihanView dari(TagihanIjk t) {
		return new TagihanView(t.getId(), t.getPermohonanId(), t.getNomorPermohonan(), t.getNik(), t.getNamaTerjamin(),
				t.getJumlahIjk(), t.getBiayaMeterai(), t.getBiayaAdministrasi(), t.getTotalTagihan(), t.getStatus(),
				t.getReferensiBayar(), t.getDibayarPada(), t.getDibuatPada());
	}
}
