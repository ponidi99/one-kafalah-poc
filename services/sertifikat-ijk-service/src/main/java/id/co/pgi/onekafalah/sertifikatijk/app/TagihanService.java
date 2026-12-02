package id.co.pgi.onekafalah.sertifikatijk.app;

import id.co.pgi.onekafalah.sertifikatijk.domain.jurnal.CoaProperties;
import id.co.pgi.onekafalah.sertifikatijk.domain.jurnal.JenisTransaksi;
import id.co.pgi.onekafalah.sertifikatijk.domain.jurnal.JurnalFah;
import id.co.pgi.onekafalah.sertifikatijk.domain.tagihan.StatusTagihan;
import id.co.pgi.onekafalah.sertifikatijk.domain.tagihan.TagihanIjk;
import id.co.pgi.onekafalah.sertifikatijk.infra.kafka.ProcessedEvent;
import id.co.pgi.onekafalah.sertifikatijk.infra.persistence.ProcessedEventRepository;
import id.co.pgi.onekafalah.sertifikatijk.infra.persistence.TagihanIjkRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** Tagihan IJK: dibuat dari {@code penjaminan.disetujui}, dilunasi lewat simulasi IFG Pay (docs/01 §4 UC1 langkah 6–7). */
@Service
public class TagihanService {

	private static final Logger log = LoggerFactory.getLogger(TagihanService.class);
	public static final String TOPIC_PENJAMINAN_DISETUJUI = "penjaminan.disetujui";
	private static final DateTimeFormatter REF_BAYAR = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

	private final TagihanIjkRepository tagihanRepository;
	private final ProcessedEventRepository processedRepository;
	private final OutboxWriter outboxWriter;
	private final CoaProperties coa;
	private final PenerbitanSertifikat penerbitanSertifikat;
	private final Clock clock;

	public TagihanService(TagihanIjkRepository tagihanRepository, ProcessedEventRepository processedRepository,
			OutboxWriter outboxWriter, CoaProperties coa, PenerbitanSertifikat penerbitanSertifikat, Clock clock) {
		this.tagihanRepository = tagihanRepository;
		this.processedRepository = processedRepository;
		this.outboxWriter = outboxWriter;
		this.coa = coa;
		this.penerbitanSertifikat = penerbitanSertifikat;
		this.clock = clock;
	}

	public record HasilBayar(Long tagihanId, StatusTagihan status, String referensiBayar, String nomorSertifikat) {
	}

	/**
	 * Idempoten per {@code eventId}: event yang sama dikirim ulang tidak membuat tagihan/jurnal kedua.
	 * Permohonan yang sudah punya tagihan (eventId lain) juga dilewati.
	 * @return {@code true} bila tagihan baru dibuat
	 */
	@Transactional
	public boolean terimaPenjaminanDisetujui(UUID eventId, PenjaminanDisetujui data, String dataJson) {
		if (processedRepository.existsById(eventId)) {
			log.info("Event {} sudah diproses, dilewati", eventId);
			return false;
		}
		OffsetDateTime sekarang = OffsetDateTime.now(clock);
		processedRepository.save(new ProcessedEvent(eventId, TOPIC_PENJAMINAN_DISETUJUI, sekarang));
		if (tagihanRepository.existsByPermohonanId(data.permohonanId())) {
			log.warn("Permohonan {} sudah memiliki tagihan; event {} dilewati", data.permohonanId(), eventId);
			return false;
		}
		TagihanIjk tagihan = tagihanRepository.save(new TagihanIjk(data.permohonanId(), data.nomorPermohonan(),
				data.terjamin().nik(), data.terjamin().nama(), data.ijk(), nol(data.biayaMeterai()),
				nol(data.biayaAdministrasi()), dataJson, sekarang));
		JurnalFah jurnal = JurnalFah.dua(JenisTransaksi.PIUTANG_IJK, data.nomorPermohonan(), LocalDate.now(clock),
				data.asalData(), coa.untuk(JenisTransaksi.PIUTANG_IJK), tagihan.getJumlahIjk());
		outboxWriter.tulis(OutboxWriter.TOPIC_FAH, data.nomorPermohonan(), "JurnalFah", jurnal);
		log.info("Tagihan {} BELUM_BAYAR dibuat untuk {} (total {}), jurnal PIUTANG_IJK di outbox", tagihan.getId(),
				data.nomorPermohonan(), tagihan.getTotalTagihan());
		return true;
	}

	@Transactional(readOnly = true)
	public List<TagihanIjk> daftar(StatusTagihan status) {
		return status == null ? tagihanRepository.findAllByOrderByIdDesc()
				: tagihanRepository.findByStatusOrderByIdDesc(status);
	}

	/** Simulasi IFG Pay: langsung sukses → LUNAS, lalu hook penerbitan sertifikat dalam transaksi yang sama. */
	@Transactional
	public HasilBayar bayar(Long id) {
		TagihanIjk tagihan = tagihanRepository.cariUntukUbah(id)
			.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Tagihan " + id + " tidak ditemukan"));
		if (tagihan.getStatus() == StatusTagihan.LUNAS) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Tagihan " + id + " sudah LUNAS");
		}
		OffsetDateTime sekarang = OffsetDateTime.now(clock);
		String referensi = "IFGPAY-" + REF_BAYAR.format(sekarang) + "-" + id;
		tagihan.lunasi(referensi, sekarang);
		String nomorSertifikat = penerbitanSertifikat.terbitkan(tagihan);
		log.info("Tagihan {} LUNAS (ref {}), sertifikat {}", id, referensi, nomorSertifikat);
		return new HasilBayar(id, tagihan.getStatus(), referensi, nomorSertifikat);
	}

	private static BigDecimal nol(BigDecimal v) {
		return v == null ? BigDecimal.ZERO : v;
	}
}
