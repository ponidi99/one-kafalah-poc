package id.co.pgi.onekafalah.originasi.app;

import id.co.pgi.onekafalah.originasi.domain.integrasi.IntegrationLog;
import id.co.pgi.onekafalah.originasi.infra.persistence.IntegrationLogRepository;
import id.co.pgi.onekafalah.originasi.infra.web.CorrelationIdFilter;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Menulis integration_log per percobaan panggilan. Transaksi sendiri (REQUIRES_NEW) agar log tetap tersimpan walau
 * transaksi pemanggil di-rollback (mis. permohonan gagal karena IFG ID tidak bisa dihubungi).
 */
@Service
public class IntegrationLogService {

	static final int MAKS_ENDPOINT = 300;
	static final int MAKS_TEKS = 2000;

	private final IntegrationLogRepository repository;
	private final JsonMapper mapper;
	private final Clock clock;

	public IntegrationLogService(IntegrationLogRepository repository, JsonMapper mapper, Clock clock) {
		this.repository = repository;
		this.mapper = mapper;
		this.clock = clock;
	}

	public record Panggilan(String kodeKoneksi, String endpoint, String metode, String requestBody,
			String responseBody, Integer httpStatus, boolean sukses, long latencyMs) {
	}

	public record LogView(Long id, String kodeKoneksi, String endpoint, String metode, JsonNode requestBody,
			JsonNode responseBody, Integer httpStatus, boolean sukses, Integer latencyMs, String correlationId,
			OffsetDateTime waktu) {
	}

	@Transactional(propagation = Propagation.REQUIRES_NEW)
	public IntegrationLog catat(Panggilan p) {
		String endpoint = p.endpoint().length() > MAKS_ENDPOINT ? p.endpoint().substring(0, MAKS_ENDPOINT)
				: p.endpoint();
		return repository.save(new IntegrationLog(p.kodeKoneksi(), endpoint, p.metode(), sebagaiJson(p.requestBody()),
				sebagaiJson(p.responseBody()), p.httpStatus(), p.sukses(), (int) Math.min(p.latencyMs(), Integer.MAX_VALUE),
				CorrelationIdFilter.current(), OffsetDateTime.now(clock)));
	}

	@Transactional(readOnly = true)
	public List<LogView> daftar(String kode, int limit) {
		return cari(kode, null, null, 0, limit).getContent();
	}

	/** Terbaru dulu; filter opsional kode koneksi, sukses, correlation id; halaman mulai 0. */
	@Transactional(readOnly = true)
	public Page<LogView> cari(String kode, Boolean sukses, String correlationId, int page, int size) {
		Map<String, Object> filter = new LinkedHashMap<>();
		filter.put("kodeKoneksi", kode);
		filter.put("sukses", sukses);
		filter.put("correlationId", correlationId);
		return repository
			.findAll(Saring.sama(filter), PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "id")))
			.map(l -> new LogView(l.getId(), l.getKodeKoneksi(), l.getEndpoint(), l.getMetode(),
					baca(l.getRequestBody()), baca(l.getResponseBody()), l.getHttpStatus(), l.isSukses(),
					l.getLatencyMs(), l.getCorrelationId(), l.getWaktu()));
	}

	/** Kolom jsonb: teks yang bukan JSON (mis. halaman error HTML, pesan exception) dibungkus {@code {"teks": ...}}. */
	String sebagaiJson(String body) {
		if (body == null || body.isBlank()) {
			return null;
		}
		try {
			return mapper.writeValueAsString(mapper.readTree(body));
		}
		catch (RuntimeException ex) {
			String teks = body.length() > MAKS_TEKS ? body.substring(0, MAKS_TEKS) : body;
			return mapper.writeValueAsString(mapper.createObjectNode().put("teks", teks));
		}
	}

	private JsonNode baca(String json) {
		return json == null ? null : mapper.readTree(json);
	}
}
