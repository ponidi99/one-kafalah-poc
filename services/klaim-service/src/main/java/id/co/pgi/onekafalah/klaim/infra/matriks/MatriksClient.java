package id.co.pgi.onekafalah.klaim.infra.matriks;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import id.co.pgi.onekafalah.klaim.infra.web.CorrelationIdFilter;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Level persetujuan klaim dari matriks kewenangan originasi: {@code GET /api/matriks/levels?proses=KLAIM&nilai=}
 * (docs/01 §6.2). Caffeine cache per nilai; dibuang seluruhnya saat {@code config.changed} MATRIKS ({@link #evict()}),
 * TTL hanya jaring pengaman. Gagal (timeout/5xx) → exception, klaim tidak disimpan.
 */
@Component
public class MatriksClient {

	public static final String PROSES = "KLAIM";
	static final Duration TIMEOUT = Duration.ofSeconds(3);

	private final RestClient restClient;
	private final Cache<String, List<LevelKewenangan>> cache = Caffeine.newBuilder()
		.maximumSize(200)
		.expireAfterWrite(Duration.ofMinutes(10))
		.build();

	public MatriksClient(@Value("${onekafalah.originasi-url}") String originasiUrl) {
		SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
		factory.setConnectTimeout(TIMEOUT);
		factory.setReadTimeout(TIMEOUT);
		this.restClient = RestClient.builder().baseUrl(originasiUrl).requestFactory(factory).build();
	}

	public List<LevelKewenangan> levels(BigDecimal nilaiKlaim) {
		String nilai = nilaiKlaim.stripTrailingZeros().toPlainString();
		return cache.get(nilai, this::ambil);
	}

	public void evict() {
		cache.invalidateAll();
	}

	List<LevelKewenangan> ambil(String nilai) {
		List<LevelKewenangan> levels = restClient.get()
			.uri(b -> b.path("/api/matriks/levels").queryParam("proses", PROSES).queryParam("nilai", nilai).build())
			.headers(h -> {
				String cid = CorrelationIdFilter.current();
				if (cid != null) {
					h.set(CorrelationIdFilter.HEADER, cid);
				}
			})
			.retrieve()
			.body(new ParameterizedTypeReference<List<LevelKewenangan>>() {
			});
		if (levels == null || levels.isEmpty()) {
			throw new IllegalStateException("Matriks kewenangan " + PROSES + " tidak mengembalikan level untuk nilai "
					+ nilai);
		}
		return List.copyOf(levels);
	}
}
