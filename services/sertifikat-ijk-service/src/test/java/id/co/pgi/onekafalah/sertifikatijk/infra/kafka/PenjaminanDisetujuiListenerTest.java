package id.co.pgi.onekafalah.sertifikatijk.infra.kafka;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import id.co.pgi.onekafalah.sertifikatijk.app.PenjaminanDisetujui;
import id.co.pgi.onekafalah.sertifikatijk.app.TagihanService;
import java.math.BigDecimal;
import java.util.UUID;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.json.JsonMapper;

class PenjaminanDisetujuiListenerTest {

	/** Contoh event docs/02 §4. */
	static final String CONTOH = """
			{ "eventId": "6f1c2a0e-8b7d-4c51-9f3e-2d8a1b0c4e01", "eventType": "PenjaminanDisetujui", "version": 1,
			  "occurredAt": "2026-12-08T09:30:00+07:00", "source": "originasi-service",
			  "correlationId": "cid-uji-b2",
			  "data": { "permohonanId": 12, "nomorPermohonan": "PRM/JKT/2026/000012", "pksId": 1, "pksVersi": 1,
			    "jenis": "CAC", "kodeCabang": "JKT", "asalData": "BARU",
			    "terjamin": { "nik": "3273011505850001", "nama": "Ahmad Fauzi", "cif": "CIF-A-20261208-0001" },
			    "plafond": 300000000, "tenorBulan": 24, "coverage": 0.75, "nilaiPenjaminan": 225000000,
			    "ijk": 4836520, "biayaMeterai": 10000, "biayaAdministrasi": 50000,
			    "tanggalMulai": "2026-12-08", "tanggalAkhir": "2028-12-08",
			    "formatNomorSertifikat": "SK/{CABANG}/{YYYY}{MM}/{SEQ6}",
			    "klaimParams": { "minKolektibilitasKlaim": 3, "minHariTunggakanKlaim": 90, "daluwarsaKlaimHari": 180,
			                     "formatNomorSkKlaim": "SKK/{CABANG}/{YYYY}/{SEQ5}" } } }
			""";

	private final TagihanService service = mock();
	private final PenjaminanDisetujuiListener listener = new PenjaminanDisetujuiListener(service,
			JsonMapper.builder().build());

	private static ConsumerRecord<String, String> rec(String value) {
		return new ConsumerRecord<>("penjaminan.disetujui", 0, 0L, "k", value);
	}

	@Test
	void contohDocs02DiteruskanKeService() {
		listener.terima(rec(CONTOH));

		ArgumentCaptor<PenjaminanDisetujui> data = ArgumentCaptor.forClass(PenjaminanDisetujui.class);
		ArgumentCaptor<String> json = ArgumentCaptor.forClass(String.class);
		verify(service).terimaPenjaminanDisetujui(eq(UUID.fromString("6f1c2a0e-8b7d-4c51-9f3e-2d8a1b0c4e01")),
				data.capture(), json.capture());
		assertThat(data.getValue().permohonanId()).isEqualTo(12L);
		assertThat(data.getValue().terjamin().nama()).isEqualTo("Ahmad Fauzi");
		assertThat(data.getValue().ijk()).isEqualByComparingTo(new BigDecimal("4836520"));
		assertThat(json.getValue()).contains("\"klaimParams\"").contains("\"formatNomorSertifikat\"");
	}

	@Test
	void pesanRusakDilewati() {
		listener.terima(rec("bukan json"));
		listener.terima(rec("{\"eventId\":\"bukan-uuid\",\"data\":{}}"));
		listener.terima(rec(CONTOH.replace("\"ijk\": 4836520,", "")));
		verifyNoInteractions(service);
	}

	@Test
	void tanpaEventIdDilewati() {
		listener.terima(rec(CONTOH.replace("\"eventId\": \"6f1c2a0e-8b7d-4c51-9f3e-2d8a1b0c4e01\",", "")));
		verify(service, org.mockito.Mockito.never()).terimaPenjaminanDisetujui(any(), any(), any());
	}
}
