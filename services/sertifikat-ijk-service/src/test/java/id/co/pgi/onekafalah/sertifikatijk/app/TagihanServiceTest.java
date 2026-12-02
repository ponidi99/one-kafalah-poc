package id.co.pgi.onekafalah.sertifikatijk.app;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import id.co.pgi.onekafalah.sertifikatijk.domain.jurnal.CoaProperties;
import id.co.pgi.onekafalah.sertifikatijk.domain.jurnal.CoaProperties.Akun;
import id.co.pgi.onekafalah.sertifikatijk.domain.jurnal.CoaProperties.Pasangan;
import id.co.pgi.onekafalah.sertifikatijk.domain.jurnal.JenisTransaksi;
import id.co.pgi.onekafalah.sertifikatijk.domain.jurnal.JurnalFah;
import id.co.pgi.onekafalah.sertifikatijk.domain.tagihan.StatusTagihan;
import id.co.pgi.onekafalah.sertifikatijk.domain.tagihan.TagihanIjk;
import id.co.pgi.onekafalah.sertifikatijk.infra.kafka.ProcessedEvent;
import id.co.pgi.onekafalah.sertifikatijk.infra.persistence.ProcessedEventRepository;
import id.co.pgi.onekafalah.sertifikatijk.infra.persistence.TagihanIjkRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class TagihanServiceTest {

	private final TagihanIjkRepository tagihanRepo = mock();
	private final ProcessedEventRepository processedRepo = mock();
	private final OutboxWriter outbox = mock();
	private final PenerbitanSertifikat penerbitan = mock();
	private final CoaProperties coa = new CoaProperties(
			new Pasangan(new Akun("1.1.3.01", "Piutang IJK"), new Akun("2.1.5.01", "Pendapatan IJK Ditangguhkan")),
			new Pasangan(new Akun("1.1.1.02", "Bank"), new Akun("1.1.3.01", "Piutang IJK")));
	private final Clock clock = Clock.fixed(Instant.parse("2026-12-08T02:30:00Z"), ZoneId.of("Asia/Jakarta"));
	private final TagihanService service = new TagihanService(tagihanRepo, processedRepo, outbox, coa, penerbitan,
			clock);

	private static PenjaminanDisetujui data() {
		return new PenjaminanDisetujui(12L, "PRM/JKT/2026/000012", "BARU",
				new PenjaminanDisetujui.Terjamin("3273011505850001", "Ahmad Fauzi", "CIF-A-1"),
				new BigDecimal("4836520"), new BigDecimal("10000"), new BigDecimal("50000"));
	}

	@Test
	void eventBaruMembuatTagihanDanJurnalPiutangIjk() {
		UUID eventId = UUID.randomUUID();
		when(tagihanRepo.save(any())).thenAnswer(i -> i.getArgument(0));

		assertThat(service.terimaPenjaminanDisetujui(eventId, data(), "{}")).isTrue();

		ArgumentCaptor<ProcessedEvent> pe = ArgumentCaptor.forClass(ProcessedEvent.class);
		verify(processedRepo).save(pe.capture());
		assertThat(pe.getValue().getEventId()).isEqualTo(eventId);

		ArgumentCaptor<TagihanIjk> t = ArgumentCaptor.forClass(TagihanIjk.class);
		verify(tagihanRepo).save(t.capture());
		assertThat(t.getValue().getStatus()).isEqualTo(StatusTagihan.BELUM_BAYAR);
		assertThat(t.getValue().getTotalTagihan()).isEqualByComparingTo("4896520");

		ArgumentCaptor<Object> j = ArgumentCaptor.forClass(Object.class);
		verify(outbox).tulis(eq(OutboxWriter.TOPIC_FAH), eq("PRM/JKT/2026/000012"), eq("JurnalFah"), j.capture());
		JurnalFah jurnal = (JurnalFah) j.getValue();
		assertThat(jurnal.jenisTransaksi()).isEqualTo(JenisTransaksi.PIUTANG_IJK);
		assertThat(jurnal.tanggal()).isEqualTo(LocalDate.of(2026, 12, 8));
		assertThat(jurnal.asalData()).isEqualTo("BARU");
		assertThat(jurnal.baris()).extracting(JurnalFah.Baris::coa, JurnalFah.Baris::posisi)
			.containsExactly(org.assertj.core.groups.Tuple.tuple("1.1.3.01", "D"),
					org.assertj.core.groups.Tuple.tuple("2.1.5.01", "K"));
		assertThat(jurnal.baris()).allSatisfy(b -> assertThat(b.jumlah()).isEqualByComparingTo("4836520"));
	}

	@Test
	void eventYangSamaDilewati() {
		UUID eventId = UUID.randomUUID();
		when(processedRepo.existsById(eventId)).thenReturn(true);

		assertThat(service.terimaPenjaminanDisetujui(eventId, data(), "{}")).isFalse();

		verify(tagihanRepo, never()).save(any());
		verify(outbox, never()).tulis(anyString(), anyString(), anyString(), any());
	}

	@Test
	void permohonanYangSudahBertagihanDilewati() {
		when(tagihanRepo.existsByPermohonanId(12L)).thenReturn(true);

		assertThat(service.terimaPenjaminanDisetujui(UUID.randomUUID(), data(), "{}")).isFalse();

		verify(processedRepo).save(any());
		verify(tagihanRepo, never()).save(any());
		verify(outbox, never()).tulis(anyString(), anyString(), anyString(), any());
	}

	private static TagihanIjk tagihan() {
		return new TagihanIjk(12L, "PRM/JKT/2026/000012", "3273011505850001", "Ahmad Fauzi",
				new BigDecimal("4836520"), new BigDecimal("10000"), new BigDecimal("50000"), "{}", OffsetDateTime.now());
	}

	@Test
	void bayarMelunasiDanMemanggilPenerbitan() {
		TagihanIjk t = tagihan();
		when(tagihanRepo.cariUntukUbah(7L)).thenReturn(Optional.of(t));
		when(penerbitan.terbitkan(t)).thenReturn("SK/JKT/202612/000001");

		TagihanService.HasilBayar hasil = service.bayar(7L);

		assertThat(hasil.status()).isEqualTo(StatusTagihan.LUNAS);
		assertThat(hasil.nomorSertifikat()).isEqualTo("SK/JKT/202612/000001");
		assertThat(hasil.referensiBayar()).isEqualTo("IFGPAY-20261208093000-7");
		assertThat(t.getStatus()).isEqualTo(StatusTagihan.LUNAS);
		assertThat(t.getDibayarPada()).isNotNull();
	}

	@Test
	void bayarTagihanLunas409DanTidakAda404() {
		TagihanIjk t = tagihan();
		t.lunasi("X", OffsetDateTime.now());
		when(tagihanRepo.cariUntukUbah(7L)).thenReturn(Optional.of(t));
		when(tagihanRepo.cariUntukUbah(8L)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> service.bayar(7L)).isInstanceOfSatisfying(ResponseStatusException.class,
				e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.CONFLICT));
		assertThatThrownBy(() -> service.bayar(8L)).isInstanceOfSatisfying(ResponseStatusException.class,
				e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
		verify(penerbitan, never()).terbitkan(any());
	}
}
