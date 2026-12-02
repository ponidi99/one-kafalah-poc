package id.co.pgi.onekafalah.originasi.app;

import id.co.pgi.onekafalah.originasi.domain.konfigurasi.KonfigurasiDraft;
import id.co.pgi.onekafalah.originasi.domain.konfigurasi.TipeKonfigurasi;
import id.co.pgi.onekafalah.originasi.domain.matriks.LevelKewenangan;
import id.co.pgi.onekafalah.originasi.domain.matriks.MatriksKewenangan;
import id.co.pgi.onekafalah.originasi.domain.matriks.MatriksKewenanganPolicy;
import id.co.pgi.onekafalah.originasi.domain.pks.StatusVersi;
import id.co.pgi.onekafalah.originasi.infra.persistence.KonfigurasiDraftRepository;
import id.co.pgi.onekafalah.originasi.infra.persistence.MatriksKewenanganRepository;
import id.co.pgi.onekafalah.originasi.infra.security.CurrentUser;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/** Matriks kewenangan per proses (docs/01 §6.2): baris aktif, level yang dibutuhkan, dan draft perubahan. */
@Service
public class MatriksService {

	private final MatriksKewenanganRepository repository;
	private final KonfigurasiDraftRepository draftRepository;
	private final AuditService auditService;
	private final JsonMapper mapper;
	private final Clock clock;

	public MatriksService(MatriksKewenanganRepository repository, KonfigurasiDraftRepository draftRepository,
			AuditService auditService, JsonMapper mapper, Clock clock) {
		this.repository = repository;
		this.draftRepository = draftRepository;
		this.auditService = auditService;
		this.mapper = mapper;
		this.clock = clock;
	}

	public record BarisView(Long id, String proses, Integer versi, Integer level, String jabatan, BigDecimal nilaiMin,
			StatusVersi status) {
	}

	/** Snapshot satu versi matriks untuk payload draft dan kolom sebelum/sesudah. */
	public record Snapshot(String proses, Integer versi, List<LevelKewenangan> baris) {
	}

	@Transactional(readOnly = true)
	public List<BarisView> aktif(String proses) {
		return barisAktif(cekProses(proses)).stream()
			.map(m -> new BarisView(m.getId(), m.getProses(), m.getVersi(), m.getLevel(), m.getJabatan(),
					m.getNilaiMin(), m.getStatus()))
			.toList();
	}

	@Transactional(readOnly = true)
	public List<LevelKewenangan> levels(String proses, BigDecimal nilai) {
		if (nilai == null || nilai.signum() < 0) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "nilai harus ≥ 0.");
		}
		return MatriksKewenanganPolicy.levels(
				barisAktif(cekProses(proses)).stream().map(MatriksKewenangan::toLevel).toList(), nilai);
	}

	/**
	 * Draft perubahan: {@code baris} digabung per level di atas baris aktif (level sama diganti, level baru
	 * ditambahkan). Payload draft = snapshot lengkap hasil gabungan.
	 */
	@Transactional
	public DraftView buatDraft(String proses, List<LevelKewenangan> baris, String catatan) {
		CurrentUser maker = KonfigurasiAkses.maker();
		String p = cekProses(proses);
		validasi(baris);
		Snapshot sebelum = snapshot(p);
		Map<Integer, LevelKewenangan> gabung = new TreeMap<>();
		sebelum.baris().forEach(b -> gabung.put(b.level(), b));
		baris.forEach(b -> gabung.put(b.level(), new LevelKewenangan(b.level(), b.jabatan().trim().toUpperCase(),
				b.nilaiMin())));
		Snapshot sesudah = new Snapshot(p, null, new ArrayList<>(gabung.values()));

		ObjectNode payload = mapper.valueToTree(sesudah);
		payload.remove("versi");
		payload.put("catatan", catatan);
		KonfigurasiDraft draft = draftRepository.save(KonfigurasiDraft.baru(TipeKonfigurasi.MATRIKS, p,
				mapper.writeValueAsString(payload), mapper.writeValueAsString(sebelum), maker.username(), catatan,
				OffsetDateTime.now(clock)));
		auditService.catat(TipeKonfigurasi.MATRIKS.name(), p, "DRAFT_DIBUAT", draft.getSebelum(), draft.getPayload());
		return DraftView.dari(draft, mapper);
	}

	Snapshot snapshot(String proses) {
		List<MatriksKewenangan> aktif = barisAktif(proses);
		Integer versi = aktif.stream().map(MatriksKewenangan::getVersi).max(Comparator.naturalOrder()).orElse(null);
		return new Snapshot(proses, versi, aktif.stream().map(MatriksKewenangan::toLevel).toList());
	}

	private List<MatriksKewenangan> barisAktif(String proses) {
		return repository.findByProsesAndStatusOrderByLevel(proses, StatusVersi.AKTIF);
	}

	private static String cekProses(String proses) {
		String p = proses == null ? "" : proses.trim().toUpperCase();
		if (!MatriksKewenanganPolicy.PROSES.contains(p)) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
					"proses harus salah satu dari " + MatriksKewenanganPolicy.PROSES + ".");
		}
		return p;
	}

	private static void validasi(List<LevelKewenangan> baris) {
		if (baris == null || baris.isEmpty()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "baris tidak boleh kosong.");
		}
		Set<Integer> level = new HashSet<>();
		for (LevelKewenangan b : baris) {
			if (b.level() <= 0 || b.jabatan() == null || b.jabatan().isBlank() || b.nilaiMin() == null
					|| b.nilaiMin().signum() < 0) {
				throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
						"Setiap baris butuh level > 0, jabatan, dan nilaiMin ≥ 0.");
			}
			if (!level.add(b.level())) {
				throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Level " + b.level() + " duplikat.");
			}
		}
	}
}
