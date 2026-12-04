package id.co.pgi.onekafalah.klaim.api.dto;

import id.co.pgi.onekafalah.klaim.domain.klaim.HasilRule;
import id.co.pgi.onekafalah.klaim.domain.klaim.Klaim;
import id.co.pgi.onekafalah.klaim.domain.klaim.StatusKlaim;
import id.co.pgi.onekafalah.klaim.domain.persetujuan.PersetujuanKlaim;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/** Respons {@code POST /api/klaim} dan {@code GET /api/klaim/{id}} (docs/02 §5) + data pengajuan dan riwayat. */
public record KlaimView(Long id, String nomor, String nomorSertifikat, StatusKlaim status, int kolektibilitas,
		int hariTunggakan, LocalDate tanggalWanprestasi, BigDecimal outstandingPokok, BigDecimal nilaiDiajukan,
		BigDecimal nilaiDisetujui, String nomorSk, List<HasilRule> checklist, List<Riwayat> riwayatPersetujuan,
		String dibuatOleh, OffsetDateTime dibuatPada) {

	public record Riwayat(Integer level, String jabatan, String keputusan, String catatan, String diputusOleh,
			OffsetDateTime diputusPada) {
	}

	private static final TypeReference<List<HasilRule>> CHECKLIST = new TypeReference<>() {
	};

	public static KlaimView dari(Klaim k, List<PersetujuanKlaim> riwayat, JsonMapper mapper) {
		return new KlaimView(k.getId(), k.getNomor(), k.getNomorSertifikat(), k.getStatus(), k.getKolektibilitas(),
				k.getHariTunggakan(), k.getTanggalWanprestasi(), utuh(k.getOutstandingPokok()),
				utuh(k.getNilaiDiajukan()), utuh(k.getNilaiDisetujui()), k.getNomorSk(),
				mapper.readValue(k.getHasilValidasi(), CHECKLIST),
				riwayat.stream()
					.map(p -> new Riwayat(p.getLevel(), p.getJabatan(), p.getKeputusan().name(), p.getCatatan(),
							p.getDiputusOleh(), p.getDiputusPada()))
					.toList(),
				k.getDibuatOleh(), k.getDibuatPada());
	}

	/** Uang ke rupiah utuh di respons (HALF_UP), mis. 180000000 bukan 180000000.00. */
	public static BigDecimal utuh(BigDecimal v) {
		return v == null ? null : v.setScale(0, RoundingMode.HALF_UP);
	}
}
