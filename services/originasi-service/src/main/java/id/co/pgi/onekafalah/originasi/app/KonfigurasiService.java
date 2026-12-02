package id.co.pgi.onekafalah.originasi.app;

import id.co.pgi.onekafalah.originasi.domain.konfigurasi.KonfigurasiDraft;
import id.co.pgi.onekafalah.originasi.domain.konfigurasi.StatusDraft;
import id.co.pgi.onekafalah.originasi.domain.konfigurasi.TipeKonfigurasi;
import id.co.pgi.onekafalah.originasi.infra.security.CurrentUser;
import id.co.pgi.onekafalah.originasi.infra.persistence.KonfigurasiDraftRepository;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Maker-checker generik untuk semua draft konfigurasi (docs/01 §6.1): submit, approve, reject.
 * Approve menerapkan draft lewat {@link ConfigApplier} sesuai tipe, menulis audit_trail dan outbox {@code config.changed}
 * dalam satu transaksi.
 */
@Service
public class KonfigurasiService {

	private static final Logger log = LoggerFactory.getLogger(KonfigurasiService.class);

	private final KonfigurasiDraftRepository draftRepository;
	private final Map<TipeKonfigurasi, ConfigApplier> appliers = new EnumMap<>(TipeKonfigurasi.class);
	private final AuditService auditService;
	private final OutboxWriter outboxWriter;
	private final ApplicationEventPublisher events;
	private final JsonMapper mapper;
	private final Clock clock;

	public KonfigurasiService(KonfigurasiDraftRepository draftRepository, List<ConfigApplier> appliers,
			AuditService auditService, OutboxWriter outboxWriter, ApplicationEventPublisher events, JsonMapper mapper,
			Clock clock) {
		this.draftRepository = draftRepository;
		appliers.forEach(a -> this.appliers.put(a.tipe(), a));
		this.auditService = auditService;
		this.outboxWriter = outboxWriter;
		this.events = events;
		this.mapper = mapper;
		this.clock = clock;
	}

	/**
	 * Isi event {@code config.changed} (docs/02 §4). Juga diterbitkan sebagai event aplikasi lokal agar cache di service
	 * ini (mis. {@link ConnectionRegistryService}) di-evict segera setelah commit approve.
	 */
	public record ConfigChanged(TipeKonfigurasi tipe, String kode, int versi) {
	}

	@Transactional(readOnly = true)
	public List<DraftView> daftar(StatusDraft status, TipeKonfigurasi tipe) {
		return draftRepository.cari(status, tipe).stream().map(d -> DraftView.dari(d, mapper)).toList();
	}

	@Transactional(readOnly = true)
	public DraftView detail(Long id) {
		return DraftView.dari(draftRepository.findById(id).orElseThrow(() -> tidakAda(id)), mapper);
	}

	@Transactional
	public DraftView submit(Long id) {
		KonfigurasiAkses.maker();
		KonfigurasiDraft draft = ambilUntukUbah(id);
		wajibStatus(draft, StatusDraft.DRAFT);
		draft.submit();
		auditService.catat(draft.getTipe().name(), draft.getReferensi(), "SUBMIT", null, statusJson(draft));
		return DraftView.dari(draft, mapper);
	}

	@Transactional
	public DraftView approve(Long id) {
		KonfigurasiDraft draft = ambilUntukUbah(id);
		CurrentUser approver = KonfigurasiAkses.checker(draft);
		wajibStatus(draft, StatusDraft.MENUNGGU_PERSETUJUAN);
		ConfigApplier applier = appliers.get(draft.getTipe());
		if (applier == null) {
			throw new ResponseStatusException(HttpStatus.CONFLICT,
					"Approve draft " + draft.getTipe() + " belum didukung.");
		}
		OffsetDateTime sekarang = OffsetDateTime.now(clock);
		ConfigApplier.Hasil hasil = applier.terapkan(draft, approver.username(), sekarang);
		draft.setujui(approver.username(), sekarang);
		auditService.catat(draft.getTipe().name(), draft.getReferensi(), "APPROVE", hasil.sebelumJson(),
				hasil.sesudahJson());
		ConfigChanged changed = new ConfigChanged(draft.getTipe(), hasil.kode(), hasil.versi());
		outboxWriter.tulis(OutboxWriter.TOPIC_CONFIG_CHANGED, draft.getTipe() + ":" + hasil.kode(), "ConfigChanged",
				changed);
		events.publishEvent(changed);
		log.info("Draft {} {} disetujui oleh {} → {} versi {} AKTIF", id, draft.getTipe(), approver.username(),
				hasil.kode(), hasil.versi());
		return DraftView.dari(draft, mapper);
	}

	@Transactional
	public DraftView reject(Long id, String catatan) {
		KonfigurasiDraft draft = ambilUntukUbah(id);
		CurrentUser approver = KonfigurasiAkses.checker(draft);
		wajibStatus(draft, StatusDraft.MENUNGGU_PERSETUJUAN);
		draft.tolak(approver.username(), OffsetDateTime.now(clock), catatan);
		auditService.catat(draft.getTipe().name(), draft.getReferensi(), "REJECT", null, statusJson(draft));
		return DraftView.dari(draft, mapper);
	}

	private KonfigurasiDraft ambilUntukUbah(Long id) {
		return draftRepository.findForUpdate(id).orElseThrow(() -> tidakAda(id));
	}

	private static void wajibStatus(KonfigurasiDraft draft, StatusDraft harus) {
		if (draft.getStatus() != harus) {
			throw new ResponseStatusException(HttpStatus.CONFLICT,
					"Draft " + draft.getId() + " berstatus " + draft.getStatus() + ", harus " + harus + ".");
		}
	}

	private String statusJson(KonfigurasiDraft draft) {
		var node = mapper.createObjectNode();
		node.put("draftId", draft.getId());
		node.put("status", draft.getStatus().name());
		node.put("catatan", draft.getCatatan());
		return mapper.writeValueAsString(node);
	}

	private static ResponseStatusException tidakAda(Long id) {
		return new ResponseStatusException(HttpStatus.NOT_FOUND, "Draft konfigurasi " + id + " tidak ditemukan.");
	}
}
