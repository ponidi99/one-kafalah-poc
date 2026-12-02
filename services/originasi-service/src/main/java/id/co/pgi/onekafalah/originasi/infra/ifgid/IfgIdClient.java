package id.co.pgi.onekafalah.originasi.infra.ifgid;

import id.co.pgi.onekafalah.originasi.app.ConnectionRegistryService;
import id.co.pgi.onekafalah.originasi.app.IntegrationLogService;
import id.co.pgi.onekafalah.originasi.domain.integrasi.IntegrasiGagalException;
import id.co.pgi.onekafalah.originasi.domain.koneksi.KoneksiAktif;
import id.co.pgi.onekafalah.originasi.infra.web.CorrelationIdFilter;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Client IFG ID (pembentukan CIF, docs/02 §1): {@code POST {url}/ifgid/v1/cif}. URL, timeout dan retry dibaca dari
 * Connection Registry kode {@code IFG_ID} pada setiap panggilan (lewat cache yang di-evict saat koneksi berubah), jadi
 * perubahan koneksi berlaku tanpa restart. Setiap percobaan ditulis ke integration_log.
 * <p>
 * {@code retry} = jumlah percobaan ulang setelah percobaan pertama; diulang hanya untuk error jaringan/timeout, 5xx dan
 * respons tak terbaca – 4xx tidak diulang.
 */
@Component
public class IfgIdClient {

	private static final Logger log = LoggerFactory.getLogger(IfgIdClient.class);

	public static final String KODE = "IFG_ID";
	static final String PATH_CIF = "/ifgid/v1/cif";
	static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(2);

	private final ConnectionRegistryService registry;
	private final IntegrationLogService integrationLog;
	private final JsonMapper mapper;
	private final HttpClient http;
	private final long jedaRetryMs;

	@Autowired
	public IfgIdClient(ConnectionRegistryService registry, IntegrationLogService integrationLog, JsonMapper mapper) {
		this(registry, integrationLog, mapper,
				HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).connectTimeout(CONNECT_TIMEOUT).build(),
				200);
	}

	IfgIdClient(ConnectionRegistryService registry, IntegrationLogService integrationLog, JsonMapper mapper,
			HttpClient http, long jedaRetryMs) {
		this.registry = registry;
		this.integrationLog = integrationLog;
		this.mapper = mapper;
		this.http = http;
		this.jedaRetryMs = jedaRetryMs;
	}

	/** @param endpoint URL yang benar-benar dipanggil (untuk ditampilkan saat demo switch A→B) */
	public record CifResult(String cif, String sumber, String endpoint) {
	}

	/** @throws IntegrasiGagalException bila semua percobaan gagal */
	public CifResult buatCif(String nik, String nama) {
		KoneksiAktif koneksi = registry.aktif(KODE);
		String endpoint = tanpaGarisMiring(koneksi.url()) + PATH_CIF;
		Map<String, String> body = new LinkedHashMap<>();
		body.put("nik", nik);
		body.put("nama", nama);
		String requestBody = mapper.writeValueAsString(body);

		HttpRequest request;
		try {
			HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(endpoint))
				.timeout(Duration.ofMillis(Math.max(1, koneksi.timeoutMs())))
				.header("Content-Type", "application/json")
				.header("Accept", "application/json")
				.POST(HttpRequest.BodyPublishers.ofString(requestBody));
			String correlationId = CorrelationIdFilter.current();
			if (correlationId != null) {
				b.header(CorrelationIdFilter.HEADER, correlationId);
			}
			request = b.build();
		}
		catch (IllegalArgumentException ex) {
			catat(endpoint, requestBody, "URL tidak valid: " + ex.getMessage(), null, false, 0);
			throw new IntegrasiGagalException(KODE, "URL IFG ID tidak valid: " + endpoint);
		}

		int maksPercobaan = 1 + Math.max(0, koneksi.retry());
		String alasan = "tidak ada percobaan";
		for (int percobaan = 1; percobaan <= maksPercobaan; percobaan++) {
			long mulai = System.nanoTime();
			try {
				HttpResponse<String> resp = http.send(request, HttpResponse.BodyHandlers.ofString());
				long latency = (System.nanoTime() - mulai) / 1_000_000;
				int status = resp.statusCode();
				CifResult hasil = status / 100 == 2 ? baca(resp.body(), endpoint) : null;
				catat(endpoint, requestBody, resp.body(), status, hasil != null, latency);
				if (hasil != null) {
					log.info("IFG ID {} → {} ({} ms, percobaan {})", endpoint, hasil.cif(), latency, percobaan);
					return hasil;
				}
				alasan = status / 100 == 2 ? "respons tanpa cif" : "HTTP " + status;
				if (status / 100 == 4) {
					break;
				}
			}
			catch (IOException ex) {
				long latency = (System.nanoTime() - mulai) / 1_000_000;
				alasan = ex.getClass().getSimpleName() + (ex.getMessage() != null ? ": " + ex.getMessage() : "");
				catat(endpoint, requestBody, alasan, null, false, latency);
			}
			catch (InterruptedException ex) {
				Thread.currentThread().interrupt();
				throw new IntegrasiGagalException(KODE, "Panggilan IFG ID dibatalkan.");
			}
			log.warn("IFG ID {} gagal (percobaan {}/{}): {}", endpoint, percobaan, maksPercobaan, alasan);
			if (percobaan < maksPercobaan && !tidur(jedaRetryMs * percobaan)) {
				break;
			}
		}
		throw new IntegrasiGagalException(KODE, "IFG ID tidak dapat dihubungi (" + endpoint + "): " + alasan);
	}

	private CifResult baca(String body, String endpoint) {
		try {
			JsonNode node = mapper.readTree(body);
			String cif = node.path("cif").asString("");
			return cif.isBlank() ? null : new CifResult(cif, node.path("sumber").asString(null), endpoint);
		}
		catch (RuntimeException ex) {
			return null;
		}
	}

	private void catat(String endpoint, String requestBody, String responseBody, Integer status, boolean sukses,
			long latencyMs) {
		try {
			integrationLog.catat(new IntegrationLogService.Panggilan(KODE, endpoint, "POST", requestBody, responseBody,
					status, sukses, latencyMs));
		}
		catch (RuntimeException ex) {
			// Log integrasi tidak boleh menggagalkan proses bisnis.
			log.error("Gagal menulis integration_log untuk {}", endpoint, ex);
		}
	}

	private static boolean tidur(long ms) {
		try {
			Thread.sleep(ms);
			return true;
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
			return false;
		}
	}

	private static String tanpaGarisMiring(String url) {
		String u = url.strip();
		while (u.endsWith("/")) {
			u = u.substring(0, u.length() - 1);
		}
		return u;
	}
}
