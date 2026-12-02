package id.co.pgi.onekafalah.originasi.infra.ijk;

import id.co.pgi.onekafalah.originasi.domain.integrasi.IntegrasiGagalException;
import id.co.pgi.onekafalah.originasi.domain.pks.PksParams;
import id.co.pgi.onekafalah.originasi.infra.web.CorrelationIdFilter;
import java.math.BigDecimal;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Client {@code sertifikat-ijk-service POST /api/ijk/hitung} (docs/02 §2), base URL dari {@code SERTIFIKAT_IJK_URL}. */
@Component
public class SertifikatIjkClient {

	private static final Logger log = LoggerFactory.getLogger(SertifikatIjkClient.class);
	public static final String KODE = "SERTIFIKAT_IJK";

	private final RestClient restClient;
	private final JsonMapper mapper;

	public SertifikatIjkClient(@Value("${onekafalah.sertifikat-ijk-url}") String baseUrl, JsonMapper mapper) {
		JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(HttpClient.newBuilder()
			.version(HttpClient.Version.HTTP_1_1)
			.connectTimeout(Duration.ofSeconds(2))
			.build());
		factory.setReadTimeout(Duration.ofSeconds(5));
		this.restClient = RestClient.builder().baseUrl(baseUrl).requestFactory(factory).build();
		this.mapper = mapper;
	}

	public record HitungRequest(BigDecimal plafond, Integer tenorBulan, BigDecimal marginPerTahun, Params params) {

		public record Params(BigDecimal coverage, PksParams.MetodeIjk metodeIjk, PksParams.SkemaAngsuran skemaAngsuran,
				BigDecimal tarifIjkPerTahun, BigDecimal biayaMeterai, BigDecimal biayaAdministrasi) {
		}
	}

	public record HitungResponse(BigDecimal nilaiPenjaminan, BigDecimal ijk, BigDecimal biayaMeterai,
			BigDecimal biayaAdministrasi, BigDecimal serviceCharge, List<JadwalBulan> jadwal) {

		public record JadwalBulan(int bulan, BigDecimal outstandingAwal, BigDecimal ijkBulan) {
		}
	}

	/**
	 * @throws ResponseStatusException 400 bila engine IJK menolak input (detail diteruskan)
	 * @throws IntegrasiGagalException bila service tidak dapat dihubungi atau error 5xx
	 */
	public HitungResponse hitung(HitungRequest request) {
		try {
			RestClient.RequestBodySpec spec = restClient.post()
				.uri("/api/ijk/hitung")
				.contentType(MediaType.APPLICATION_JSON)
				.accept(MediaType.APPLICATION_JSON);
			String correlationId = CorrelationIdFilter.current();
			if (correlationId != null) {
				spec = spec.header(CorrelationIdFilter.HEADER, correlationId);
			}
			HitungResponse hasil = spec.body(request).retrieve().body(HitungResponse.class);
			if (hasil == null) {
				throw new IntegrasiGagalException(KODE, "Respons sertifikat-ijk-service kosong.");
			}
			return hasil;
		}
		catch (RestClientResponseException ex) {
			if (ex.getStatusCode().is4xxClientError()) {
				throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
						"Perhitungan IJK ditolak: " + detail(ex.getResponseBodyAsString()));
			}
			log.warn("sertifikat-ijk-service menjawab {}: {}", ex.getStatusCode(), ex.getResponseBodyAsString());
			throw new IntegrasiGagalException(KODE, "sertifikat-ijk-service error " + ex.getStatusCode().value() + ".");
		}
		catch (RestClientException ex) {
			log.warn("sertifikat-ijk-service tidak dapat dihubungi: {}", ex.toString());
			throw new IntegrasiGagalException(KODE, "sertifikat-ijk-service tidak dapat dihubungi.");
		}
	}

	private String detail(String problemJson) {
		try {
			JsonNode node = mapper.readTree(problemJson);
			return node.path("detail").asString(problemJson);
		}
		catch (RuntimeException ex) {
			return problemJson;
		}
	}
}
