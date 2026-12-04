package id.co.pgi.onekafalah.klaim.app;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import id.co.pgi.onekafalah.klaim.domain.sertifikat.SertifikatRef;
import id.co.pgi.onekafalah.klaim.infra.kafka.ProcessedEvent;
import id.co.pgi.onekafalah.klaim.infra.persistence.ProcessedEventRepository;
import id.co.pgi.onekafalah.klaim.infra.persistence.SertifikatRefRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class SertifikatRefServiceTest {

	private final SertifikatRefRepository repo = mock();
	private final ProcessedEventRepository processed = mock();
	private final SertifikatRefService service = new SertifikatRefService(repo, processed, Clock.systemUTC());

	static final SertifikatTerbit DATA = new SertifikatTerbit("SK/JKT/202612/000002", 3L, "3273011505850001",
			"Ahmad Fauzi", "JKT", "BARU", new BigDecimal("225000000"), new BigDecimal("0.75"),
			LocalDate.parse("2026-12-08"), LocalDate.parse("2028-12-08"), "LUNAS");

	@Test
	void eventBaruDisimpanAktif() {
		UUID id = UUID.randomUUID();

		assertThat(service.terimaSertifikatTerbit(id, DATA, "{\"minKolektibilitasKlaim\":3}")).isTrue();

		ArgumentCaptor<SertifikatRef> s = ArgumentCaptor.forClass(SertifikatRef.class);
		verify(repo).save(s.capture());
		assertThat(s.getValue().getNomor()).isEqualTo("SK/JKT/202612/000002");
		assertThat(s.getValue().getStatus()).isEqualTo("AKTIF");
		assertThat(s.getValue().getNamaTerjamin()).isEqualTo("Ahmad Fauzi");
		assertThat(s.getValue().getKlaimParams()).contains("minKolektibilitasKlaim");
		ArgumentCaptor<ProcessedEvent> p = ArgumentCaptor.forClass(ProcessedEvent.class);
		verify(processed).save(p.capture());
		assertThat(p.getValue().getEventId()).isEqualTo(id);
	}

	@Test
	void eventIdSamaDilewati() {
		UUID id = UUID.randomUUID();
		when(processed.existsById(id)).thenReturn(true);

		assertThat(service.terimaSertifikatTerbit(id, DATA, "{}")).isFalse();
		verify(repo, never()).save(any());
	}

	@Test
	void nomorSudahAdaTidakDitimpa() {
		when(repo.existsById("SK/JKT/202612/000002")).thenReturn(true);

		assertThat(service.terimaSertifikatTerbit(UUID.randomUUID(), DATA, "{}")).isFalse();
		verify(repo, never()).save(any());
		verify(processed).save(any());
	}
}
