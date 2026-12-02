package id.co.pgi.onekafalah.originasi.app;

import id.co.pgi.onekafalah.originasi.domain.konfigurasi.KonfigurasiDraft;
import id.co.pgi.onekafalah.originasi.domain.konfigurasi.TipeKonfigurasi;
import id.co.pgi.onekafalah.originasi.domain.pks.PksVersi;
import id.co.pgi.onekafalah.originasi.infra.persistence.PksVersiRepository;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Approve draft PKS: versi aktif → NONAKTIF, versi baru (max+1) → AKTIF. */
@Component
public class PksConfigApplier implements ConfigApplier {

	private final PksVersiRepository versiRepository;
	private final PksService pksService;
	private final JsonMapper mapper;

	public PksConfigApplier(PksVersiRepository versiRepository, PksService pksService, JsonMapper mapper) {
		this.versiRepository = versiRepository;
		this.pksService = pksService;
		this.mapper = mapper;
	}

	@Override
	public TipeKonfigurasi tipe() {
		return TipeKonfigurasi.PKS;
	}

	@Override
	public Hasil terapkan(KonfigurasiDraft draft, String disetujuiOleh, OffsetDateTime waktu) {
		Long pksId = Long.valueOf(draft.getReferensi());
		String sebelum = pksService.snapshot(pksService.versiAktif(pksId));
		JsonNode payload = mapper.readTree(draft.getPayload());
		int versiBaru = versiRepository.maxVersi(pksId) + 1;

		versiRepository.nonaktifkan(pksId);
		JsonNode catatan = payload.get("catatan");
		PksVersi baru = versiRepository.save(PksVersi.aktifBaru(pksId, versiBaru,
				mapper.writeValueAsString(payload.get("params")),
				LocalDate.parse(payload.get("berlakuMulai").asString()), draft.getDibuatOleh(), disetujuiOleh, waktu,
				catatan == null || catatan.isNull() ? null : catatan.asString()));
		return new Hasil(draft.getReferensi(), versiBaru, sebelum, pksService.snapshot(baru));
	}
}
