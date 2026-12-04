package id.co.pgi.onekafalah.klaim.infra.kafka;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import id.co.pgi.onekafalah.klaim.app.SertifikatRefService;
import id.co.pgi.onekafalah.klaim.app.SertifikatTerbit;
import java.util.UUID;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.json.JsonMapper;

class SertifikatTerbitListenerTest {

	/** Event nyata dari topic sertifikat.terbit di onekafalah-dev (B3, 3 Des 2026). */
	static final String NYATA = """
			{"data": {"nik": "3273011505850001", "nama": "Ahmad Fauzi", "asalData": "BARU", "coverage": 0.75,
			 "statusIjk": "LUNAS", "kodeCabang": "JKT", "klaimParams": {"daluwarsaKlaimHari": 180,
			 "formatNomorSkKlaim": "SKK/{CABANG}/{YYYY}/{SEQ5}", "minHariTunggakanKlaim": 90, "minKolektibilitasKlaim": 3},
			 "permohonanId": 3, "tanggalAkhir": "2028-12-08", "tanggalMulai": "2026-12-08", "nilaiPenjaminan": 225000000,
			 "nomorSertifikat": "SK/JKT/202612/000002"}, "source": "sertifikat-ijk-service",
			 "eventId": "cc8e7b68-f0dd-4743-af98-1522335ac399", "version": 1, "eventType": "SertifikatTerbit",
			 "occurredAt": "2026-12-03T12:44:53.698391169+07:00", "correlationId": "b3-route-test"}
			""";

	private final SertifikatRefService service = mock();
	private final SertifikatTerbitListener listener = new SertifikatTerbitListener(service, JsonMapper.builder().build());

	private static ConsumerRecord<String, String> rec(String v) {
		return new ConsumerRecord<>("sertifikat.terbit", 0, 0L, "k", v);
	}

	@Test
	void eventNyataDiteruskan() {
		listener.terima(rec(NYATA));

		ArgumentCaptor<SertifikatTerbit> data = ArgumentCaptor.forClass(SertifikatTerbit.class);
		ArgumentCaptor<String> params = ArgumentCaptor.forClass(String.class);
		verify(service).terimaSertifikatTerbit(eq(UUID.fromString("cc8e7b68-f0dd-4743-af98-1522335ac399")),
				data.capture(), params.capture());
		assertThat(data.getValue().nomorSertifikat()).isEqualTo("SK/JKT/202612/000002");
		assertThat(data.getValue().nilaiPenjaminan()).isEqualByComparingTo("225000000");
		assertThat(data.getValue().tanggalAkhir()).hasToString("2028-12-08");
		assertThat(params.getValue()).contains("\"minKolektibilitasKlaim\":3").contains("SKK/{CABANG}");
	}

	@Test
	void pesanRusakDilewati() {
		listener.terima(rec("bukan json"));
		listener.terima(rec("{\"eventId\":\"" + UUID.randomUUID() + "\",\"data\":{\"nik\":\"1\"}}"));
		listener.terima(rec(NYATA.replace("\"klaimParams\"", "\"lain\"")));

		verifyNoInteractions(service);
	}
}
