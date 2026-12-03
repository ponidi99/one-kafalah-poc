package id.co.pgi.onekafalah.klaim.api.dto;

import id.co.pgi.onekafalah.klaim.domain.sertifikat.SertifikatRef;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Item {@code GET /api/sertifikat-ref}. {@code nama} = nama terjamin (sama dengan sertifikat-ijk). */
public record SertifikatRefView(String nomor, String nik, String nama, String kodeCabang, String asalData,
		BigDecimal nilaiPenjaminan, BigDecimal coverage, LocalDate tanggalMulai, LocalDate tanggalAkhir,
		String statusIjk, String status, JsonNode klaimParams, OffsetDateTime diperbaruiPada) {

	public static SertifikatRefView dari(SertifikatRef s, JsonMapper mapper) {
		return new SertifikatRefView(s.getNomor(), s.getNik(), s.getNamaTerjamin(), s.getKodeCabang(),
				s.getAsalData(), s.getNilaiPenjaminan(), s.getCoverage(), s.getTanggalMulai(), s.getTanggalAkhir(),
				s.getStatusIjk(), s.getStatus(), mapper.readTree(s.getKlaimParams()), s.getDiperbaruiPada());
	}
}
