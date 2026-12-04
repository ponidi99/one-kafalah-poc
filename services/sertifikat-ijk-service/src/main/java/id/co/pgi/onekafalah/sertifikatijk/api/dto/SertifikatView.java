package id.co.pgi.onekafalah.sertifikatijk.api.dto;

import id.co.pgi.onekafalah.sertifikatijk.domain.sertifikat.Sertifikat;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Item {@code GET /api/sertifikat} dan detail (docs/02 §2). {@code nama} = nama terjamin. */
public record SertifikatView(Long id, String nomor, Long permohonanId, String nomorPermohonan, Long pksId,
		Integer pksVersi, String nomorPks, String namaMitra, String kodeCabang, String asalData, String nik,
		String nama, String cif, BigDecimal plafond, BigDecimal coverage, BigDecimal nilaiPenjaminan,
		Integer tenorBulan, LocalDate tanggalMulai, LocalDate tanggalAkhir, BigDecimal ijk, String statusIjk,
		String status, JsonNode klaimParams, OffsetDateTime diterbitkanPada) {

	public static SertifikatView dari(Sertifikat s, JsonMapper mapper) {
		return new SertifikatView(s.getId(), s.getNomor(), s.getPermohonanId(), s.getNomorPermohonan(), s.getPksId(),
				s.getPksVersi(), s.getNomorPks(), s.getNamaMitra(), s.getKodeCabang(), s.getAsalData(), s.getNik(),
				s.getNamaTerjamin(), s.getCif(), s.getPlafond(), s.getCoverage(), s.getNilaiPenjaminan(),
				s.getTenorBulan(), s.getTanggalMulai(), s.getTanggalAkhir(), s.getIjk(), s.getStatusIjk(),
				s.getStatus(), mapper.readTree(s.getKlaimParams()), s.getDiterbitkanPada());
	}
}
