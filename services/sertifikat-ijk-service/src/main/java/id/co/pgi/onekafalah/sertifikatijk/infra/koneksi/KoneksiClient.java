package id.co.pgi.onekafalah.sertifikatijk.infra.koneksi;

import id.co.pgi.onekafalah.sertifikatijk.infra.web.CorrelationIdFilter;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;

/** Membaca koneksi aktif dari Connection Registry originasi: {@code GET /api/koneksi/{kode}/aktif} (docs/02 §1). */
@Component
public class KoneksiClient {

	static final Duration TIMEOUT = Duration.ofSeconds(2);

	private final RestClient restClient;

	public KoneksiClient(@Value("${onekafalah.originasi-url}") String originasiUrl) {
		SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
		factory.setConnectTimeout(TIMEOUT);
		factory.setReadTimeout(TIMEOUT);
		this.restClient = RestClient.builder().baseUrl(originasiUrl).requestFactory(factory).build();
	}

	/**
	 * Nilai {@code url} koneksi aktif (untuk KAFKA_TOPIC = nama topic).
	 * @throws RuntimeException bila 4xx/5xx, timeout, atau field {@code url} kosong
	 */
	public String urlAktif(String kode) {
		JsonNode body = restClient.get()
			.uri("/api/koneksi/{kode}/aktif", kode)
			.headers(h -> {
				String cid = CorrelationIdFilter.current();
				if (cid != null) {
					h.set(CorrelationIdFilter.HEADER, cid);
				}
			})
			.retrieve()
			.body(JsonNode.class);
		JsonNode url = body == null ? null : body.get("url");
		if (url == null || url.isNull() || url.asString().isBlank()) {
			throw new IllegalStateException("Koneksi " + kode + " tidak memiliki field url");
		}
		return url.asString().trim();
	}
}
