package id.co.pgi.onekafalah.sertifikatijk.app;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import id.co.pgi.onekafalah.sertifikatijk.domain.jurnal.CoaProperties;
import id.co.pgi.onekafalah.sertifikatijk.domain.jurnal.CoaProperties.Akun;
import id.co.pgi.onekafalah.sertifikatijk.domain.jurnal.CoaProperties.Pasangan;
import id.co.pgi.onekafalah.sertifikatijk.domain.jurnal.JenisTransaksi;
import id.co.pgi.onekafalah.sertifikatijk.domain.jurnal.JurnalFah;
import id.co.pgi.onekafalah.sertifikatijk.domain.sertifikat.Sertifikat;
import id.co.pgi.onekafalah.sertifikatijk.domain.tagihan.TagihanIjk;
import id.co.pgi.onekafalah.sertifikatijk.infra.koneksi.PksClient;
import id.co.pgi.onekafalah.sertifikatijk.infra.persistence.NomorUrutRepository;
import id.co.pgi.onekafalah.sertifikatijk.infra.persistence.SertifikatRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;

class PenerbitanSertifikatServiceTest {

	/** Snapshot data event penjaminan.disetujui seperti yang dikirim originasi (docs/02 §4). */
	static final String DATA = """
			{"permohonanId":12,"nomorPermohonan":"PRM/JKT/2026/000012","pksId":1,"pksVersi":2,"jenis":"CAC",
			 "kodeCabang":"JKT","asalData":"BARU","terjamin":{"nik":"3273011505850001","nama":"Ahmad Fauzi","cif":"CIF-A-1"},
			 "plafond":300000000,"tenorBulan":24,"coverage":0.75,"nilaiPenjaminan":225000000,"ijk":4836520,
			 "biayaMeterai":10000,"biayaAdministrasi":50000,"tanggalMulai":"2026-12-08","tanggalAkhir":"2028-12-08",
			 "formatNomorSertifikat":"SK/{CABANG}/{YYYY}{MM}/{SEQ6}",
			 "klaimParams":{"minKolektibilitasKlaim":3,"minHariTunggakanKlaim":90,"daluwarsaKlaimHari":180,
			                "formatNomorSkKlaim":"SKK/{CABANG}/{YYYY}/{SEQ5}"}}""";

	private final SertifikatRepository sertifikatRepo = mock();
	private final NomorUrutRepository nomorUrut = mock();
	private final PksClient pksClient = mock();
	private final OutboxWriter outbox = mock();
	private final CoaProperties coa = new CoaProperties(
			new Pasangan(new Akun("1.1.3.01", "Piutang IJK"), new Akun("2.1.5.01", "Pendapatan IJK Ditangguhkan")),
			new Pasangan(new Akun("1.1.1.02", "Bank"), new Akun("1.1.3.01", "Piutang IJK")));
	private final JsonMapper mapper = JsonMapper.builder().build();
	private final Clock clock = Clock.fixed(Instant.parse("2026-12-08T02:35:00Z"), ZoneId.of("Asia/Jakarta"));
	private final PenerbitanSertifikatService service = new PenerbitanSertifikatService(sertifikatRepo, nomorUrut,
			pksClient, outbox, coa, mapper, clock);

	private static TagihanIjk tagihan(String data) {
		TagihanIjk t = new TagihanIjk(12L, "PRM/JKT/2026/000012", "3273011505850001", "Ahmad Fauzi",
				new BigDecimal("4836520"), new BigDecimal("10000"), new BigDecimal("50000"), data,
				OffsetDateTime.parse("2026-12-08T09:30:00+07:00"));
		ReflectionTestUtils.setField(t, "id", 7L);
		return t;
	}

	@Test
	void terbitkanNomorSertifikatOutboxDanJurnalPenerimaanIjk() {
		when(sertifikatRepo.findByTagihanId(7L)).thenReturn(Optional.empty());
		when(pksClient.info(1L)).thenReturn(Optional.of(new PksClient.InfoPks("PKS-001", "Bank Syariah Nusantara (dummy)")));
		when(nomorUrut.berikutnya("SK/JKT/202612/{SEQ6}")).thenReturn(1L);
		when(sertifikatRepo.save(any())).thenAnswer(i -> i.getArgument(0));

		String nomor = service.terbitkan(tagihan(DATA));

		assertThat(nomor).isEqualTo("SK/JKT/202612/000001");
		ArgumentCaptor<Sertifikat> s = ArgumentCaptor.forClass(Sertifikat.class);
		verify(sertifikatRepo).save(s.capture());
		Sertifikat sert = s.getValue();
		assertThat(sert.getTagihanId()).isEqualTo(7L);
		assertThat(sert.getPksVersi()).isEqualTo(2);
		assertThat(sert.getNamaMitra()).isEqualTo("Bank Syariah Nusantara (dummy)");
		assertThat(sert.getNomorPks()).isEqualTo("PKS-001");
		assertThat(sert.getNilaiPenjaminan()).isEqualByComparingTo("225000000");
		assertThat(sert.getIjk()).isEqualByComparingTo("4836520");
		assertThat(sert.getStatus()).isEqualTo("AKTIF");
		assertThat(sert.getStatusIjk()).isEqualTo("LUNAS");
		assertThat(mapper.readTree(sert.getKlaimParams()).get("minKolektibilitasKlaim").asInt()).isEqualTo(3);
		assertThat(sert.getTanggalAkhir()).isEqualTo(LocalDate.of(2028, 12, 8));

		ArgumentCaptor<Object> terbit = ArgumentCaptor.forClass(Object.class);
		verify(outbox).tulis(eq("sertifikat.terbit"), eq(nomor), eq("SertifikatTerbit"), terbit.capture());
		var ev = (PenerbitanSertifikatService.SertifikatTerbit) terbit.getValue();
		assertThat(ev.nomorSertifikat()).isEqualTo(nomor);
		assertThat(ev.statusIjk()).isEqualTo("LUNAS");
		assertThat(ev.klaimParams().get("formatNomorSkKlaim").asString()).isEqualTo("SKK/{CABANG}/{YYYY}/{SEQ5}");
		assertThat(mapper.valueToTree(ev).has("nama")).isTrue();

		ArgumentCaptor<Object> j = ArgumentCaptor.forClass(Object.class);
		verify(outbox).tulis(eq(OutboxWriter.TOPIC_FAH), eq(nomor), eq("JurnalFah"), j.capture());
		JurnalFah jurnal = (JurnalFah) j.getValue();
		assertThat(jurnal.jenisTransaksi()).isEqualTo(JenisTransaksi.PENERIMAAN_IJK);
		assertThat(jurnal.referensi()).isEqualTo(nomor);
		assertThat(jurnal.tanggal()).isEqualTo(LocalDate.of(2026, 12, 8));
		assertThat(jurnal.baris()).extracting(JurnalFah.Baris::coa, JurnalFah.Baris::posisi)
			.containsExactly(org.assertj.core.groups.Tuple.tuple("1.1.1.02", "D"),
					org.assertj.core.groups.Tuple.tuple("1.1.3.01", "K"));
		assertThat(jurnal.baris()).allSatisfy(b -> assertThat(b.jumlah()).isEqualByComparingTo("4836520"));
	}

	@Test
	void originasiTidakTerjangkauTetapTerbitTanpaNamaMitra() {
		when(sertifikatRepo.findByTagihanId(7L)).thenReturn(Optional.empty());
		when(pksClient.info(1L)).thenReturn(Optional.empty());
		when(nomorUrut.berikutnya(any())).thenReturn(5L);
		when(sertifikatRepo.save(any())).thenAnswer(i -> i.getArgument(0));

		assertThat(service.terbitkan(tagihan(DATA))).isEqualTo("SK/JKT/202612/000005");
		ArgumentCaptor<Sertifikat> s = ArgumentCaptor.forClass(Sertifikat.class);
		verify(sertifikatRepo).save(s.capture());
		assertThat(s.getValue().getNamaMitra()).isNull();
	}

	@Test
	void formatKosongMemakaiDefaultSeed() {
		when(sertifikatRepo.findByTagihanId(7L)).thenReturn(Optional.empty());
		when(pksClient.info(1L)).thenReturn(Optional.empty());
		when(nomorUrut.berikutnya("SK/JKT/202612/{SEQ6}")).thenReturn(2L);
		when(sertifikatRepo.save(any())).thenAnswer(i -> i.getArgument(0));

		String tanpaFormat = DATA.replace("\"formatNomorSertifikat\":\"SK/{CABANG}/{YYYY}{MM}/{SEQ6}\",", "");
		assertThat(service.terbitkan(tagihan(tanpaFormat))).isEqualTo("SK/JKT/202612/000002");
	}

	@Test
	void sudahAdaSertifikatUntukTagihanTidakTerbitLagi() {
		Sertifikat ada = mock();
		when(ada.getNomor()).thenReturn("SK/JKT/202612/000001");
		when(sertifikatRepo.findByTagihanId(7L)).thenReturn(Optional.of(ada));

		assertThat(service.terbitkan(tagihan(DATA))).isEqualTo("SK/JKT/202612/000001");
		verifyNoInteractions(nomorUrut, outbox, pksClient);
		verify(sertifikatRepo, never()).save(any());
	}

	@Test
	void snapshotTidakLengkapDitolak422() {
		when(sertifikatRepo.findByTagihanId(7L)).thenReturn(Optional.empty());
		String tanpaKlaimParams = DATA.substring(0, DATA.indexOf(",\n \"klaimParams\"")) + "}";

		assertThatThrownBy(() -> service.terbitkan(tagihan(tanpaKlaimParams)))
			.isInstanceOf(ResponseStatusException.class)
			.satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(422));
		verify(nomorUrut, never()).berikutnya(any());
		verifyNoInteractions(outbox);
	}

	@Test
	void formatTidakValidDitolak422() {
		when(sertifikatRepo.findByTagihanId(7L)).thenReturn(Optional.empty());
		when(pksClient.info(anyLong())).thenReturn(Optional.empty());

		assertThatThrownBy(() -> service.terbitkan(tagihan(DATA.replace("{SEQ6}", "{NOMOR}"))))
			.isInstanceOf(ResponseStatusException.class);
		verifyNoInteractions(outbox);
	}
}
