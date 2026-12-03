package id.co.pgi.onekafalah.originasi.app;

import id.co.pgi.onekafalah.originasi.infra.persistence.AuditTrailRepository;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Pembacaan audit_trail untuk layar audit (filter opsional, terbaru dulu, paging). */
@Service
public class AuditQueryService {

	private final AuditTrailRepository repository;
	private final JsonMapper mapper;

	public AuditQueryService(AuditTrailRepository repository, JsonMapper mapper) {
		this.repository = repository;
		this.mapper = mapper;
	}

	/** {@code user} = kolom pengguna. */
	public record AuditView(Long id, String entitas, String entitasId, String aksi, String user, JsonNode sebelum,
			JsonNode sesudah, String correlationId, OffsetDateTime waktu) {
	}

	public record Filter(String entitas, String entitasId, String aksi, String user) {
	}

	@Transactional(readOnly = true)
	public Page<AuditView> cari(Filter f, int page, int size) {
		Map<String, Object> filter = new LinkedHashMap<>();
		filter.put("entitas", f.entitas() == null ? null : f.entitas().strip().toUpperCase());
		filter.put("entitasId", f.entitasId());
		filter.put("aksi", f.aksi() == null ? null : f.aksi().strip().toUpperCase());
		filter.put("pengguna", f.user());
		return repository
			.findAll(Saring.sama(filter), PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "id")))
			.map(a -> new AuditView(a.getId(), a.getEntitas(), a.getEntitasId(), a.getAksi(), a.getPengguna(),
					baca(a.getSebelum()), baca(a.getSesudah()), a.getCorrelationId(), a.getWaktu()));
	}

	private JsonNode baca(String json) {
		return json == null ? null : mapper.readTree(json);
	}
}
