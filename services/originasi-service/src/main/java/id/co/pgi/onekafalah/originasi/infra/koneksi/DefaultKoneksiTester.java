package id.co.pgi.onekafalah.originasi.infra.koneksi;

import id.co.pgi.onekafalah.originasi.app.IntegrationLogService;
import id.co.pgi.onekafalah.originasi.app.KoneksiTester;
import id.co.pgi.onekafalah.originasi.domain.koneksi.HasilUji;
import id.co.pgi.onekafalah.originasi.domain.koneksi.KoneksiAktif;
import id.co.pgi.onekafalah.originasi.domain.koneksi.KoneksiValidator;
import id.co.pgi.onekafalah.originasi.domain.koneksi.TipeKoneksi;
import id.co.pgi.onekafalah.originasi.infra.web.CorrelationIdFilter;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.sql.Connection;
import java.sql.Driver;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import org.apache.kafka.clients.admin.AdminClient;
import org.apache.kafka.clients.admin.AdminClientConfig;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.admin.TopicDescription;
import org.apache.kafka.common.errors.UnknownTopicOrPartitionException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaAdmin;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * Test koneksi nyata (docs/01 §6.3). Setiap test ditulis ke integration_log (kode koneksi, endpoint, hasil, latency).
 * Pesan hasil tidak pernah memuat password.
 */
@Component
public class DefaultKoneksiTester implements KoneksiTester {

	private static final Logger log = LoggerFactory.getLogger(DefaultKoneksiTester.class);

	private final IntegrationLogService integrationLog;
	private final SecretResolver secrets;
	private final KafkaAdmin kafkaAdmin;
	private final JsonMapper mapper;
	private final Clock clock;
	private final HttpClient http = HttpClient.newBuilder()
		.version(HttpClient.Version.HTTP_1_1)
		.connectTimeout(Duration.ofSeconds(3))
		.build();

	public DefaultKoneksiTester(IntegrationLogService integrationLog, SecretResolver secrets, KafkaAdmin kafkaAdmin,
			JsonMapper mapper, Clock clock) {
		this.integrationLog = integrationLog;
		this.secrets = secrets;
		this.kafkaAdmin = kafkaAdmin;
		this.mapper = mapper;
		this.clock = clock;
	}

	private record Hasil(boolean sukses, String pesan, Integer httpStatus, String endpoint, String metode) {
	}

	@Override
	public HasilUji uji(KoneksiAktif k) {
		long mulai = System.nanoTime();
		Hasil h;
		try {
			h = switch (TipeKoneksi.dari(k.tipe())) {
				case REST -> rest(k);
				case DATABASE -> database(k);
				case KAFKA_TOPIC -> kafka(k);
			};
		}
		catch (RuntimeException ex) {
			h = new Hasil(false, "Gagal: " + ringkas(ex), null, k.url(), "TEST");
		}
		long latency = (System.nanoTime() - mulai) / 1_000_000;
		HasilUji hasil = new HasilUji(h.sukses(), latency, h.pesan(), OffsetDateTime.now(clock));
		log.info("Test koneksi {} ({}) {} → {} ({} ms)", k.kode(), k.tipe(), h.endpoint(),
				h.sukses() ? "SUKSES" : "GAGAL", latency);
		catat(k, h, latency);
		return hasil;
	}

	private Hasil rest(KoneksiAktif k) {
		String endpoint = tanpaGarisMiring(k.url()) + "/health";
		try {
			HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(endpoint))
				.timeout(Duration.ofMillis(k.timeoutMs()))
				.GET();
			String cid = CorrelationIdFilter.current();
			if (cid != null) {
				b.header(CorrelationIdFilter.HEADER, cid);
			}
			HttpResponse<String> resp = http.send(b.build(), HttpResponse.BodyHandlers.ofString());
			boolean ok = resp.statusCode() / 100 == 2;
			return new Hasil(ok, ok ? "OK (HTTP " + resp.statusCode() + ")" : "HTTP " + resp.statusCode(),
					resp.statusCode(), endpoint, "GET");
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
			return new Hasil(false, "Dibatalkan", null, endpoint, "GET");
		}
		catch (Exception ex) {
			return new Hasil(false, "Gagal: " + ringkas(ex), null, endpoint, "GET");
		}
	}

	private Hasil database(KoneksiAktif k) {
		String password = secrets.password(k.secretRef());
		if (password == null) {
			return new Hasil(false, "Env var " + k.secretRef() + " tidak tersedia di pod.", null, k.url(), "JDBC");
		}
		Properties props = new Properties();
		props.setProperty("user", k.username());
		props.setProperty("password", password);
		String detik = String.valueOf(Math.max(1, (k.timeoutMs() + 999) / 1000));
		props.setProperty("connectTimeout", detik);
		props.setProperty("loginTimeout", detik);
		props.setProperty("socketTimeout", detik);
		try {
			Driver driver = DriverManager.getDriver(k.url());
			try (Connection c = driver.connect(k.url(), props); Statement st = c.createStatement()) {
				st.setQueryTimeout(Integer.parseInt(detik));
				try (ResultSet rs = st.executeQuery("select 1")) {
					rs.next();
				}
			}
			return new Hasil(true, "OK (select 1 ke " + KoneksiValidator.namaDatabase(k.url()) + ")", null, k.url(),
					"JDBC");
		}
		catch (Exception ex) {
			return new Hasil(false, "Gagal: " + ringkas(ex), null, k.url(), "JDBC");
		}
	}

	private Hasil kafka(KoneksiAktif k) {
		String topic = k.url().strip();
		Map<String, Object> conf = new HashMap<>(kafkaAdmin.getConfigurationProperties());
		conf.put(AdminClientConfig.REQUEST_TIMEOUT_MS_CONFIG, k.timeoutMs());
		conf.put(AdminClientConfig.DEFAULT_API_TIMEOUT_MS_CONFIG, k.timeoutMs());
		String endpoint = "kafka:" + topic;
		try (AdminClient admin = AdminClient.create(conf)) {
			try {
				TopicDescription d = admin.describeTopics(List.of(topic))
					.allTopicNames()
					.get(k.timeoutMs(), TimeUnit.MILLISECONDS)
					.get(topic);
				return new Hasil(true, "OK (topic " + topic + " ada, " + d.partitions().size() + " partisi)", null,
						endpoint, "DESCRIBE");
			}
			catch (ExecutionException ex) {
				if (!(ex.getCause() instanceof UnknownTopicOrPartitionException)) {
					throw ex;
				}
			}
			admin.createTopics(List.of(new NewTopic(topic, 1, (short) 1)))
				.all()
				.get(k.timeoutMs(), TimeUnit.MILLISECONDS);
			return new Hasil(true, "OK (topic " + topic + " dibuat, 1 partisi)", null, endpoint, "CREATE");
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
			return new Hasil(false, "Dibatalkan", null, endpoint, "DESCRIBE");
		}
		catch (Exception ex) {
			return new Hasil(false, "Gagal: " + ringkas(ex), null, endpoint, "DESCRIBE");
		}
	}

	private void catat(KoneksiAktif k, Hasil h, long latency) {
		try {
			var resp = mapper.createObjectNode().put("sukses", h.sukses()).put("pesan", h.pesan());
			var req = mapper.createObjectNode().put("test", true).put("tipe", k.tipe());
			integrationLog.catat(new IntegrationLogService.Panggilan(k.kode(), h.endpoint(), h.metode(),
					mapper.writeValueAsString(req), mapper.writeValueAsString(resp), h.httpStatus(), h.sukses(),
					latency));
		}
		catch (RuntimeException ex) {
			log.error("Gagal menulis integration_log test koneksi {}", k.kode(), ex);
		}
	}

	static String ringkas(Throwable ex) {
		Throwable t = ex;
		while ((t instanceof ExecutionException || t.getMessage() == null) && t.getCause() != null) {
			t = t.getCause();
		}
		String m = t.getClass().getSimpleName() + (t.getMessage() != null ? ": " + t.getMessage() : "");
		return m.length() > 300 ? m.substring(0, 300) : m;
	}

	private static String tanpaGarisMiring(String url) {
		String u = url.strip();
		while (u.endsWith("/")) {
			u = u.substring(0, u.length() - 1);
		}
		return u;
	}
}
