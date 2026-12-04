package id.co.pgi.onekafalah.sertifikatijk.infra.koneksi;

import id.co.pgi.onekafalah.sertifikatijk.infra.web.CorrelationIdFilter;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;

/**
 * Nomor PKS dan nama mitra (makful lahu) untuk Sertifikat Kafalah: {@code GET ${ORIGINASI_URL}/api/pks/{pksId}}
 * (docs/02 §1, field {@code pks.nomorPks}, {@code pks.namaMitra}). Event {@code penjaminan.disetujui} hanya membawa
 * {@code pksId}. Hasil sukses di-cache (mitra/nomor PKS tidak berubah antar versi); gagal → kosong, tidak dilempar,
 * supaya penerbitan sertifikat tidak gagal karena originasi lambat.
 */
@Component
public class PksClient {

	private static final Logger log = LoggerFactory.getLogger(PksClient.class);
	static final Duration TIMEOUT = Duration.ofSeconds(2);

	public record InfoPks(String nomorPks, String namaMitra) {
	}

	private final RestClient restClient;
	private final Map<Long, InfoPks> cache = new ConcurrentHashMap<>();

	public PksClient(@Value("${onekafalah.originasi-url}") String originasiUrl) {
		SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
		factory.setConnectTimeout(TIMEOUT);
		factory.setReadTimeout(TIMEOUT);
		this.restClient = RestClient.builder().baseUrl(originasiUrl).requestFactory(factory).build();
	}

	public Optional<InfoPks> info(Long pksId) {
		InfoPks c = cache.get(pksId);
		if (c != null) {
			return Optional.of(c);
		}
		try {
			JsonNode body = restClient.get()
				.uri("/api/pks/{pksId}", pksId)
				.headers(h -> {
					String cid = CorrelationIdFilter.current();
					if (cid != null) {
						h.set(CorrelationIdFilter.HEADER, cid);
					}
				})
				.retrieve()
				.body(JsonNode.class);
			JsonNode pks = body == null ? null : body.get("pks");
			String nomor = teks(pks, "nomorPks");
			String mitra = teks(pks, "namaMitra");
			if (nomor == null || mitra == null) {
				throw new IllegalStateException("respons tanpa pks.nomorPks/pks.namaMitra");
			}
			InfoPks info = new InfoPks(nomor, mitra);
			cache.put(pksId, info);
			return Optional.of(info);
		}
		catch (RuntimeException ex) {
			log.warn("Info PKS {} dari originasi tidak terbaca ({}); sertifikat tetap terbit tanpa nama mitra", pksId,
					ex.toString());
			return Optional.empty();
		}
	}

	private static String teks(JsonNode node, String field) {
		JsonNode v = node == null ? null : node.get(field);
		return v == null || v.isNull() || v.asString().isBlank() ? null : v.asString();
	}
}
