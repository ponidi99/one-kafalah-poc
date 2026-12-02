package id.co.pgi.onekafalah.originasi.infra.ifgid;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sun.net.httpserver.HttpServer;
import id.co.pgi.onekafalah.originasi.app.ConnectionRegistryService;
import id.co.pgi.onekafalah.originasi.app.IntegrationLogService;
import id.co.pgi.onekafalah.originasi.domain.integrasi.IntegrasiGagalException;
import id.co.pgi.onekafalah.originasi.domain.koneksi.KoneksiAktif;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.json.JsonMapper;

/** Server HTTP JDK di localhost (bukan Docker/WireMock): menguji timeout, retry dan integration_log per percobaan. */
class IfgIdClientTest {

	private final JsonMapper mapper = JsonMapper.builder().build();
	private final ConnectionRegistryService registry = mock();
	private final IntegrationLogService integrationLog = mock();
	private final Deque<int[]> skenario = new ArrayDeque<>(); // {status, delayMs}
	private final AtomicInteger jumlahPanggilan = new AtomicInteger();
	private HttpServer server;
	private IfgIdClient client;
	private String baseUrl;

	@BeforeEach
	void setUp() throws IOException {
		server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.createContext("/a/ifgid/v1/cif", ex -> {
			jumlahPanggilan.incrementAndGet();
			int[] s = skenario.isEmpty() ? new int[] { 200, 0 } : skenario.poll();
			ex.getRequestBody().readAllBytes();
			if (s[1] > 0) {
				try {
					Thread.sleep(s[1]);
				}
				catch (InterruptedException e) {
					Thread.currentThread().interrupt();
				}
			}
			byte[] body = (s[0] == 200 ? "{\"cif\":\"CIF-A-20261208-0001\",\"sumber\":\"IFG-ID-A\"}"
					: "<html>error</html>").getBytes(StandardCharsets.UTF_8);
			ex.getResponseHeaders().add("Content-Type", "application/json");
			try {
				ex.sendResponseHeaders(s[0], body.length);
				ex.getResponseBody().write(body);
			}
			catch (IOException ignored) {
				// klien sudah timeout
			}
			ex.close();
		});
		server.start();
		baseUrl = "http://127.0.0.1:" + server.getAddress().getPort() + "/a/";
		HttpClient http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1)
			.connectTimeout(Duration.ofSeconds(1)).build();
		client = new IfgIdClient(registry, integrationLog, mapper, http, 1);
	}

	@AfterEach
	void tearDown() {
		server.stop(0);
	}

	private void koneksi(int timeoutMs, int retry) {
		when(registry.aktif("IFG_ID"))
			.thenReturn(new KoneksiAktif("IFG_ID", "REST", baseUrl, null, null, timeoutMs, retry, 1));
	}

	private List<IntegrationLogService.Panggilan> logs() {
		ArgumentCaptor<IntegrationLogService.Panggilan> c = ArgumentCaptor.forClass(IntegrationLogService.Panggilan.class);
		verify(integrationLog, atLeastOnce()).catat(c.capture());
		return c.getAllValues();
	}

	@Test
	void suksesMengembalikanCifDanMenulisSatuLog() {
		koneksi(3000, 2);

		IfgIdClient.CifResult hasil = client.buatCif("3273011505850001", "Ahmad Fauzi");

		assertThat(hasil.cif()).startsWith("CIF-A-");
		assertThat(hasil.sumber()).isEqualTo("IFG-ID-A");
		assertThat(hasil.endpoint()).isEqualTo(baseUrl.substring(0, baseUrl.length() - 1) + "/ifgid/v1/cif");
		List<IntegrationLogService.Panggilan> l = logs();
		assertThat(l).hasSize(1);
		assertThat(l.getFirst().kodeKoneksi()).isEqualTo("IFG_ID");
		assertThat(l.getFirst().metode()).isEqualTo("POST");
		assertThat(l.getFirst().httpStatus()).isEqualTo(200);
		assertThat(l.getFirst().sukses()).isTrue();
		assertThat(l.getFirst().requestBody()).contains("3273011505850001");
	}

	@Test
	void error5xxDiulangSesuaiRetryRegistry() {
		koneksi(3000, 2);
		skenario.add(new int[] { 503, 0 });
		skenario.add(new int[] { 500, 0 });

		assertThat(client.buatCif("3273011505850001", "Ahmad Fauzi").cif()).startsWith("CIF-A-");

		assertThat(jumlahPanggilan).hasValue(3);
		assertThat(logs()).extracting(IntegrationLogService.Panggilan::httpStatus).containsExactly(503, 500, 200);
	}

	@Test
	void error4xxTidakDiulang() {
		koneksi(3000, 2);
		skenario.add(new int[] { 400, 0 });

		assertThatThrownBy(() -> client.buatCif("3273011505850001", "Ahmad Fauzi"))
			.isInstanceOf(IntegrasiGagalException.class).hasMessageContaining("HTTP 400");
		assertThat(jumlahPanggilan).hasValue(1);
	}

	@Test
	void timeoutDariRegistryDanSemuaPercobaanTercatat() {
		koneksi(150, 1);
		skenario.add(new int[] { 200, 800 });
		skenario.add(new int[] { 200, 800 });

		assertThatThrownBy(() -> client.buatCif("3273011505850001", "Ahmad Fauzi"))
			.isInstanceOf(IntegrasiGagalException.class).hasMessageContaining("Timeout");
		List<IntegrationLogService.Panggilan> l = logs();
		assertThat(l).hasSize(2).allSatisfy(p -> {
			assertThat(p.sukses()).isFalse();
			assertThat(p.httpStatus()).isNull();
		});
	}

	@Test
	void hostTidakDikenalGagalDenganLog() {
		when(registry.aktif("IFG_ID")).thenReturn(
				new KoneksiAktif("IFG_ID", "REST", "http://host-tidak-ada.invalid:8080/x", null, null, 500, 0, 1));

		assertThatThrownBy(() -> client.buatCif("3273011505850001", "Ahmad Fauzi"))
			.isInstanceOf(IntegrasiGagalException.class);
		assertThat(logs()).hasSize(1);
	}
}
