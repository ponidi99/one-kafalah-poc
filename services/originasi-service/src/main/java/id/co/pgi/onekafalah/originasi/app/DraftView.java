package id.co.pgi.onekafalah.originasi.app;

import id.co.pgi.onekafalah.originasi.domain.konfigurasi.KonfigurasiDraft;
import id.co.pgi.onekafalah.originasi.domain.konfigurasi.StatusDraft;
import id.co.pgi.onekafalah.originasi.domain.konfigurasi.TipeKonfigurasi;
import java.time.OffsetDateTime;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Draft konfigurasi untuk API (payload dan sebelum sebagai JSON, untuk diff di inbox approver). */
public record DraftView(Long id, TipeKonfigurasi tipe, String referensi, StatusDraft status, JsonNode payload,
		JsonNode sebelum, JsonNode hasilUji, String dibuatOleh, OffsetDateTime dibuatPada, String diputusOleh,
		OffsetDateTime diputusPada, String catatan) {

	public static DraftView dari(KonfigurasiDraft d, JsonMapper mapper) {
		return new DraftView(d.getId(), d.getTipe(), d.getReferensi(), d.getStatus(), baca(mapper, d.getPayload()),
				baca(mapper, d.getSebelum()), baca(mapper, d.getHasilUji()), d.getDibuatOleh(), d.getDibuatPada(),
				d.getDiputusOleh(), d.getDiputusPada(), d.getCatatan());
	}

	private static JsonNode baca(JsonMapper mapper, String json) {
		return json == null ? null : mapper.readTree(json);
	}
}
