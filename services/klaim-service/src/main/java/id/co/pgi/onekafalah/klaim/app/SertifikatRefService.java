package id.co.pgi.onekafalah.klaim.app;

import id.co.pgi.onekafalah.klaim.domain.sertifikat.SertifikatRef;
import id.co.pgi.onekafalah.klaim.infra.kafka.ProcessedEvent;
import id.co.pgi.onekafalah.klaim.infra.persistence.ProcessedEventRepository;
import id.co.pgi.onekafalah.klaim.infra.persistence.SertifikatRefRepository;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Read model {@code sertifikat_ref}: diisi dari {@code sertifikat.terbit} secara idempoten. */
@Service
public class SertifikatRefService {

	public static final String TOPIC_SERTIFIKAT_TERBIT = "sertifikat.terbit";

	private static final Logger log = LoggerFactory.getLogger(SertifikatRefService.class);

	private final SertifikatRefRepository repository;
	private final ProcessedEventRepository processedRepository;
	private final Clock clock;

	public SertifikatRefService(SertifikatRefRepository repository, ProcessedEventRepository processedRepository,
			Clock clock) {
		this.repository = repository;
		this.processedRepository = processedRepository;
		this.clock = clock;
	}

	/**
	 * Simpan sertifikat dari event. Idempoten dua lapis: eventId sudah diproses → lewati; nomor sudah ada (mis. event
	 * diterbitkan ulang dengan eventId baru) → lewati agar status KLAIM tidak tertimpa.
	 *
	 * @return true bila baris baru disimpan
	 */
	@Transactional
	public boolean terimaSertifikatTerbit(UUID eventId, SertifikatTerbit data, String klaimParamsJson) {
		if (processedRepository.existsById(eventId)) {
			log.info("Event {} sudah diproses, dilewati", eventId);
			return false;
		}
		OffsetDateTime sekarang = OffsetDateTime.now(clock);
		processedRepository.save(new ProcessedEvent(eventId, TOPIC_SERTIFIKAT_TERBIT, sekarang));
		if (repository.existsById(data.nomorSertifikat())) {
			log.warn("Sertifikat {} sudah ada di sertifikat_ref; event {} dilewati", data.nomorSertifikat(), eventId);
			return false;
		}
		repository.save(new SertifikatRef(data.nomorSertifikat(), data.nik(), data.nama(), data.kodeCabang(),
				data.asalData(), data.nilaiPenjaminan(), data.coverage(), data.tanggalMulai(), data.tanggalAkhir(),
				data.statusIjk(), klaimParamsJson, sekarang));
		log.info("Sertifikat {} ({}) disimpan di sertifikat_ref", data.nomorSertifikat(), data.nama());
		return true;
	}

	@Transactional(readOnly = true)
	public List<SertifikatRef> cari(String nik, String nomor) {
		if (nomor != null && !nomor.isBlank()) {
			return repository.findById(nomor.trim())
				.filter(s -> nik == null || nik.isBlank() || s.getNik().equals(nik.trim()))
				.map(List::of)
				.orElse(List.of());
		}
		return nik == null || nik.isBlank() ? repository.findAllByOrderByDiperbaruiPadaDesc()
				: repository.findByNikOrderByDiperbaruiPadaDesc(nik.trim());
	}
}
