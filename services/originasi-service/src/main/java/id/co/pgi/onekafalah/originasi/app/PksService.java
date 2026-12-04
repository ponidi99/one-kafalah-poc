package id.co.pgi.onekafalah.originasi.app;

import id.co.pgi.onekafalah.originasi.domain.konfigurasi.KonfigurasiDraft;
import id.co.pgi.onekafalah.originasi.domain.konfigurasi.TipeKonfigurasi;
import id.co.pgi.onekafalah.originasi.domain.pks.Pks;
import id.co.pgi.onekafalah.originasi.domain.pks.PksParams;
import id.co.pgi.onekafalah.originasi.domain.pks.PksVersi;
import id.co.pgi.onekafalah.originasi.domain.pks.StatusVersi;
import id.co.pgi.onekafalah.originasi.infra.persistence.KonfigurasiDraftRepository;
import id.co.pgi.onekafalah.originasi.infra.persistence.PksRepository;
import id.co.pgi.onekafalah.originasi.infra.persistence.PksVersiRepository;
import id.co.pgi.onekafalah.originasi.infra.security.CurrentUser;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/** PKS berversi (docs/01 §5.1): baca versi aktif/riwayat dan buat draft perubahan parameter. */
@Service
public class PksService {

	private final PksRepository pksRepository;
	private final PksVersiRepository versiRepository;
	private final KonfigurasiDraftRepository draftRepository;
	private final AuditService auditService;
	private final JsonMapper mapper;
	private final Clock clock;

	public PksService(PksRepository pksRepository, PksVersiRepository versiRepository,
			KonfigurasiDraftRepository draftRepository, AuditService auditService, JsonMapper mapper, Clock clock) {
		this.pksRepository = pksRepository;
		this.versiRepository = versiRepository;
		this.draftRepository = draftRepository;
		this.auditService = auditService;
		this.mapper = mapper;
		this.clock = clock;
	}

	public record PksRingkas(Long id, String nomorPks, String kodeMitra, String namaMitra, String kodeProduk,
			String namaProduk, LocalDate tanggalAwal, LocalDate tanggalAkhir, boolean aktif, Integer versiAktif,
			Long pksVersiIdAktif, LocalDate berlakuMulai) {
	}

	public record VersiView(Long id, Integer versi, StatusVersi status, LocalDate berlakuMulai, JsonNode params,
			String dibuatOleh, String disetujuiOleh, OffsetDateTime disetujuiPada, String catatan) {
	}

	public record PksDetail(PksRingkas pks, List<VersiView> riwayatVersi, List<DraftView> draft) {
	}

	/** Dipakai service lain dan rules: params versi aktif. */
	public record PksAktif(Long pksId, String nomorPks, Long pksVersiId, Integer versi, LocalDate berlakuMulai,
			LocalDate tanggalAwal, LocalDate tanggalAkhir, JsonNode params) {
	}

	@Transactional(readOnly = true)
	public List<PksRingkas> daftar() {
		Map<Long, PksVersi> aktif = versiRepository.findByStatus(StatusVersi.AKTIF).stream()
			.collect(Collectors.toMap(PksVersi::getPksId, Function.identity()));
		return pksRepository.findAllWithMitraProduk().stream().map(p -> ringkas(p, aktif.get(p.getId()))).toList();
	}

	@Transactional(readOnly = true)
	public PksDetail detail(Long pksId) {
		Pks pks = cariPks(pksId);
		List<PksVersi> riwayat = versiRepository.findByPksIdOrderByVersiDesc(pksId);
		PksVersi aktif = riwayat.stream().filter(v -> v.getStatus() == StatusVersi.AKTIF).findFirst().orElse(null);
		List<DraftView> draft = draftRepository
			.findByTipeAndReferensiOrderByDibuatPadaDesc(TipeKonfigurasi.PKS, String.valueOf(pksId)).stream()
			.map(d -> DraftView.dari(d, mapper))
			.toList();
		return new PksDetail(ringkas(pks, aktif), riwayat.stream().map(this::view).toList(), draft);
	}

	@Transactional(readOnly = true)
	public PksAktif aktif(Long pksId) {
		Pks pks = cariPks(pksId);
		PksVersi v = versiAktif(pksId);
		return new PksAktif(pks.getId(), pks.getNomorPks(), v.getId(), v.getVersi(), v.getBerlakuMulai(),
				pks.getTanggalAwal(), pks.getTanggalAkhir(), mapper.readTree(v.getParams()));
	}

	/**
	 * Draft perubahan parameter. {@code perubahan} boleh sebagian; digabung di atas params aktif dan divalidasi.
	 * Payload draft = {@code {params (lengkap), berlakuMulai, catatan}}; sebelum = snapshot versi aktif.
	 */
	@Transactional
	public DraftView buatDraft(Long pksId, Map<String, Object> perubahan, LocalDate berlakuMulai, String catatan) {
		CurrentUser maker = KonfigurasiAkses.maker();
		Pks pks = cariPks(pksId);
		if (berlakuMulai.isBefore(pks.getTanggalAwal()) || berlakuMulai.isAfter(pks.getTanggalAkhir())) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
					"berlakuMulai harus di dalam masa berlaku PKS (" + pks.getTanggalAwal() + " s.d. "
							+ pks.getTanggalAkhir() + ").");
		}
		PksVersi aktif = versiAktif(pksId);
		ObjectNode params;
		try {
			params = PksParams.gabung(mapper, aktif.getParams(), perubahan);
		}
		catch (PksParams.ParamsTidakValidException ex) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage());
		}
		ObjectNode payload = mapper.createObjectNode();
		payload.set("params", params);
		payload.put("berlakuMulai", berlakuMulai.toString());
		payload.put("catatan", catatan);

		KonfigurasiDraft draft = draftRepository.save(KonfigurasiDraft.baru(TipeKonfigurasi.PKS,
				String.valueOf(pksId), mapper.writeValueAsString(payload), snapshot(aktif), maker.username(), catatan,
				OffsetDateTime.now(clock)));
		auditService.catat(TipeKonfigurasi.PKS.name(), String.valueOf(pksId), "DRAFT_DIBUAT", draft.getSebelum(),
				draft.getPayload());
		return DraftView.dari(draft, mapper);
	}

	/** Snapshot {versi, berlakuMulai, params} untuk kolom sebelum/sesudah. */
	String snapshot(PksVersi v) {
		ObjectNode s = mapper.createObjectNode();
		s.put("pksVersiId", v.getId());
		s.put("versi", v.getVersi());
		s.put("berlakuMulai", v.getBerlakuMulai().toString());
		s.set("params", mapper.readTree(v.getParams()));
		return mapper.writeValueAsString(s);
	}

	/** Snapshot versi PKS yang dipakai saat submit (bukan versi aktif sekarang) – untuk event saat persetujuan selesai. */
	public record VersiSnapshot(Long pksVersiId, Integer versi, JsonNode params) {
	}

	VersiSnapshot snapshotVersi(Long pksVersiId) {
		PksVersi v = versiRepository.findById(pksVersiId)
			.orElseThrow(() -> new IllegalStateException("pks_versi " + pksVersiId + " tidak ditemukan."));
		return new VersiSnapshot(v.getId(), v.getVersi(), mapper.readTree(v.getParams()));
	}

	/** Nomor versi untuk {@code pks_versi.id} (null bila tidak ada). */
	Integer versiDari(Long pksVersiId) {
		return versiRepository.findById(pksVersiId).map(PksVersi::getVersi).orElse(null);
	}

	PksVersi versiAktif(Long pksId) {
		return versiRepository.findByPksIdAndStatus(pksId, StatusVersi.AKTIF)
			.orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT,
					"PKS " + pksId + " tidak memiliki versi AKTIF."));
	}

	private Pks cariPks(Long pksId) {
		return pksRepository.findWithMitraProduk(pksId)
			.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "PKS " + pksId + " tidak ditemukan."));
	}

	private PksRingkas ringkas(Pks p, PksVersi aktif) {
		return new PksRingkas(p.getId(), p.getNomorPks(), p.getMitra().getKode(), p.getMitra().getNama(),
				p.getProduk().getKode(), p.getProduk().getNama(), p.getTanggalAwal(), p.getTanggalAkhir(), p.isAktif(),
				aktif != null ? aktif.getVersi() : null, aktif != null ? aktif.getId() : null,
				aktif != null ? aktif.getBerlakuMulai() : null);
	}

	private VersiView view(PksVersi v) {
		return new VersiView(v.getId(), v.getVersi(), v.getStatus(), v.getBerlakuMulai(), mapper.readTree(v.getParams()),
				v.getDibuatOleh(), v.getDisetujuiOleh(), v.getDisetujuiPada(), v.getCatatan());
	}
}
