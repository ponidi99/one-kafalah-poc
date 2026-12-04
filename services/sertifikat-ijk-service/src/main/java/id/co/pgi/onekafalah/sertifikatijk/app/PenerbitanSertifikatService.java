package id.co.pgi.onekafalah.sertifikatijk.app;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import id.co.pgi.onekafalah.sertifikatijk.domain.jurnal.CoaProperties;
import id.co.pgi.onekafalah.sertifikatijk.domain.jurnal.JenisTransaksi;
import id.co.pgi.onekafalah.sertifikatijk.domain.jurnal.JurnalFah;
import id.co.pgi.onekafalah.sertifikatijk.domain.sertifikat.FormatNomor;
import id.co.pgi.onekafalah.sertifikatijk.domain.sertifikat.Sertifikat;
import id.co.pgi.onekafalah.sertifikatijk.domain.tagihan.TagihanIjk;
import id.co.pgi.onekafalah.sertifikatijk.infra.koneksi.PksClient;
import id.co.pgi.onekafalah.sertifikatijk.infra.persistence.NomorUrutRepository;
import id.co.pgi.onekafalah.sertifikatijk.infra.persistence.SertifikatRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Penerbitan Sertifikat Kafalah (docs/01 §4 UC1 langkah 7) dari snapshot {@code penjaminan.disetujui} di tagihan:
 * nomor dari {@code formatNomorSertifikat} PKS + sequence {@code nomor_urut}, simpan sertifikat (dengan snapshot
 * {@code klaimParams}), outbox {@code sertifikat.terbit} dan jurnal {@code PENERIMAAN_IJK} – semuanya dalam transaksi
 * bayar. Idempoten per tagihan.
 */
@Service
public class PenerbitanSertifikatService implements PenerbitanSertifikat {

	private static final Logger log = LoggerFactory.getLogger(PenerbitanSertifikatService.class);
	public static final String TOPIC_SERTIFIKAT_TERBIT = "sertifikat.terbit";
	/** Seed PKS (docs/01 §5.1); dipakai hanya bila event lama tidak membawa format. */
	static final String FORMAT_DEFAULT = "SK/{CABANG}/{YYYY}{MM}/{SEQ6}";

	private final SertifikatRepository sertifikatRepository;
	private final NomorUrutRepository nomorUrutRepository;
	private final PksClient pksClient;
	private final OutboxWriter outboxWriter;
	private final CoaProperties coa;
	private final JsonMapper mapper;
	private final Clock clock;

	public PenerbitanSertifikatService(SertifikatRepository sertifikatRepository,
			NomorUrutRepository nomorUrutRepository, PksClient pksClient, OutboxWriter outboxWriter,
			CoaProperties coa, JsonMapper mapper, Clock clock) {
		this.sertifikatRepository = sertifikatRepository;
		this.nomorUrutRepository = nomorUrutRepository;
		this.pksClient = pksClient;
		this.outboxWriter = outboxWriter;
		this.coa = coa;
		this.mapper = mapper;
		this.clock = clock;
	}

	/** Field snapshot {@code penjaminan.disetujui} (docs/02 §4) yang dipakai sertifikat. */
	@JsonIgnoreProperties(ignoreUnknown = true)
	record DataPermohonan(Long permohonanId, String nomorPermohonan, Long pksId, Integer pksVersi, String kodeCabang,
			String asalData, Sertifikat.Terjamin terjamin, BigDecimal plafond, Integer tenorBulan,
			BigDecimal coverage, BigDecimal nilaiPenjaminan, LocalDate tanggalMulai, LocalDate tanggalAkhir,
			String formatNomorSertifikat, JsonNode klaimParams) {

		boolean lengkap() {
			return permohonanId != null && nomorPermohonan != null && pksId != null && pksVersi != null
					&& kodeCabang != null && asalData != null && terjamin != null && terjamin.nik() != null
					&& terjamin.nama() != null && plafond != null && tenorBulan != null && coverage != null
					&& nilaiPenjaminan != null && tanggalMulai != null && tanggalAkhir != null && klaimParams != null
					&& klaimParams.isObject();
		}
	}

	/** Isi event {@code sertifikat.terbit} (docs/02 §4), dikonsumsi klaim-service untuk cache {@code sertifikat_ref}. */
	public record SertifikatTerbit(String nomorSertifikat, Long permohonanId, String nik, String nama,
			String kodeCabang, String asalData, BigDecimal nilaiPenjaminan, BigDecimal coverage,
			LocalDate tanggalMulai, LocalDate tanggalAkhir, String statusIjk, JsonNode klaimParams) {
	}

	@Override
	@Transactional(propagation = Propagation.MANDATORY)
	public String terbitkan(TagihanIjk tagihan) {
		Optional<Sertifikat> ada = sertifikatRepository.findByTagihanId(tagihan.getId());
		if (ada.isPresent()) {
			log.warn("Tagihan {} sudah memiliki sertifikat {}", tagihan.getId(), ada.get().getNomor());
			return ada.get().getNomor();
		}
		DataPermohonan d = baca(tagihan);
		// HTTP ke originasi sebelum mengunci nomor_urut, agar kunci sequence dipegang sesingkat mungkin.
		Optional<PksClient.InfoPks> pks = pksClient.info(d.pksId());

		OffsetDateTime sekarang = OffsetDateTime.now(clock);
		LocalDate hariIni = sekarang.toLocalDate();
		String format = d.formatNomorSertifikat();
		if (format == null || format.isBlank()) {
			log.warn("Permohonan {} tanpa formatNomorSertifikat; memakai default {}", d.nomorPermohonan(),
					FORMAT_DEFAULT);
			format = FORMAT_DEFAULT;
		}
		FormatNomor fmt;
		try {
			fmt = FormatNomor.resolve(format, d.kodeCabang(), hariIni);
		}
		catch (IllegalArgumentException ex) {
			throw tidakDapatDiproses("Format nomor sertifikat PKS tidak valid: " + ex.getMessage());
		}
		String nomor = fmt.nomor(nomorUrutRepository.berikutnya(fmt.prefix()));

		Sertifikat s = sertifikatRepository.save(new Sertifikat(nomor, tagihan.getId(), d.permohonanId(),
				d.nomorPermohonan(), d.pksId(), d.pksVersi(), pks.map(PksClient.InfoPks::nomorPks).orElse(null),
				pks.map(PksClient.InfoPks::namaMitra).orElse(null), d.kodeCabang(), d.asalData(), d.terjamin(),
				d.plafond(), d.coverage(), d.nilaiPenjaminan(), d.tenorBulan(), d.tanggalMulai(), d.tanggalAkhir(),
				tagihan.getJumlahIjk(), mapper.writeValueAsString(d.klaimParams()), sekarang));

		outboxWriter.tulis(TOPIC_SERTIFIKAT_TERBIT, nomor, "SertifikatTerbit",
				new SertifikatTerbit(nomor, s.getPermohonanId(), s.getNik(), s.getNamaTerjamin(), s.getKodeCabang(),
						s.getAsalData(), s.getNilaiPenjaminan(), s.getCoverage(), s.getTanggalMulai(),
						s.getTanggalAkhir(), s.getStatusIjk(), d.klaimParams()));
		JurnalFah jurnal = JurnalFah.dua(JenisTransaksi.PENERIMAAN_IJK, nomor, hariIni, d.asalData(),
				coa.untuk(JenisTransaksi.PENERIMAAN_IJK), tagihan.getJumlahIjk());
		outboxWriter.tulis(OutboxWriter.TOPIC_FAH, nomor, "JurnalFah", jurnal);
		log.info("Sertifikat {} terbit untuk {} (tagihan {}), outbox sertifikat.terbit + jurnal PENERIMAAN_IJK", nomor,
				d.nomorPermohonan(), tagihan.getId());
		return nomor;
	}

	private DataPermohonan baca(TagihanIjk tagihan) {
		DataPermohonan d;
		try {
			d = mapper.readValue(tagihan.getDataPermohonan(), DataPermohonan.class);
		}
		catch (JacksonException ex) {
			throw tidakDapatDiproses("Snapshot permohonan tagihan " + tagihan.getId() + " tidak terbaca.");
		}
		if (d == null || !d.lengkap()) {
			throw tidakDapatDiproses("Snapshot permohonan tagihan " + tagihan.getId()
					+ " tidak lengkap untuk penerbitan sertifikat.");
		}
		return d;
	}

	private static ResponseStatusException tidakDapatDiproses(String pesan) {
		log.error(pesan);
		return new ResponseStatusException(HttpStatusCode.valueOf(422), pesan);
	}
}
