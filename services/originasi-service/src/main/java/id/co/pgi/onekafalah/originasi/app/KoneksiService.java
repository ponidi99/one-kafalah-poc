package id.co.pgi.onekafalah.originasi.app;

import id.co.pgi.onekafalah.originasi.domain.koneksi.HasilUji;
import id.co.pgi.onekafalah.originasi.domain.koneksi.Koneksi;
import id.co.pgi.onekafalah.originasi.domain.koneksi.KoneksiAktif;
import id.co.pgi.onekafalah.originasi.domain.koneksi.KoneksiValidator;
import id.co.pgi.onekafalah.originasi.domain.konfigurasi.KonfigurasiDraft;
import id.co.pgi.onekafalah.originasi.domain.konfigurasi.StatusDraft;
import id.co.pgi.onekafalah.originasi.domain.konfigurasi.TipeKonfigurasi;
import id.co.pgi.onekafalah.originasi.infra.persistence.KoneksiRepository;
import id.co.pgi.onekafalah.originasi.infra.persistence.KonfigurasiDraftRepository;
import id.co.pgi.onekafalah.originasi.infra.security.CurrentUser;
import id.co.pgi.onekafalah.originasi.infra.security.UserContext;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * Connection Registry (docs/01 §6.3, docs/02 §1): daftar, koneksi aktif untuk service lain, draft perubahan dan test
 * koneksi. Approve lewat {@link KonfigurasiService} → {@link KoneksiConfigApplier}.
 */
@Service
public class KoneksiService {

	private static final Set<StatusDraft> TERBUKA = Set.of(StatusDraft.DRAFT, StatusDraft.MENUNGGU_PERSETUJUAN);

	private final KoneksiRepository repository;
	private final KonfigurasiDraftRepository draftRepository;
	private final KoneksiTester tester;
	private final AuditService auditService;
	private final JsonMapper mapper;
	private final Clock clock;
	private final TransactionTemplate tx;
	private final Set<String> secretRefDiizinkan;

	public KoneksiService(KoneksiRepository repository, KonfigurasiDraftRepository draftRepository,
			KoneksiTester tester, AuditService auditService, JsonMapper mapper, Clock clock,
			PlatformTransactionManager txManager,
			@Value("${onekafalah.koneksi.secret-refs:ODS_PASSWORD}") Set<String> secretRefDiizinkan) {
		this.repository = repository;
		this.draftRepository = draftRepository;
		this.tester = tester;
		this.auditService = auditService;
		this.mapper = mapper;
		this.clock = clock;
		this.tx = new TransactionTemplate(txManager);
		this.secretRefDiizinkan = new LinkedHashSet<>(secretRefDiizinkan);
	}

	/** Body draft: field yang tidak diisi diambil dari koneksi aktif. */
	public record DraftRequest(String url, String username, String secretRef, Integer timeoutMs, Integer retry,
			String catatan) {
	}

	/**
	 * Satu baris per koneksi aktif + draft yang masih terbuka ({@code draft}); {@code draftId}/{@code draftStatus}/
	 * {@code testTerakhir} = draft terbuka terbaru (untuk layar Connection Registry).
	 */
	public record KoneksiView(String kode, String nama, String tipe, String url, String username, String secretRef,
			int timeoutMs, int retry, String status, int versi, String diubahOleh, OffsetDateTime diubahPada,
			Long draftId, StatusDraft draftStatus, JsonNode testTerakhir, List<DraftView> draft) {
	}

	/** Koneksi aktif tanpa secret/username (dipakai service lain, mis. FAH_TOPIC). */
	public record AktifView(String kode, String nama, String tipe, String url, int timeoutMs, int retry, int versi) {
	}

	@Transactional(readOnly = true)
	public List<KoneksiView> daftar() {
		Map<String, List<KonfigurasiDraft>> drafts = draftRepository.cari(null, TipeKonfigurasi.KONEKSI)
			.stream()
			.filter(d -> TERBUKA.contains(d.getStatus()))
			.collect(Collectors.groupingBy(KonfigurasiDraft::getReferensi));
		return repository.findAll().stream().sorted(Comparator.comparing(Koneksi::getKode)).map(k -> {
			List<DraftView> d = drafts.getOrDefault(k.getKode(), List.of()).stream()
				.map(x -> DraftView.dari(x, mapper))
				.toList();
			DraftView terbaru = d.isEmpty() ? null : d.getFirst();
			return new KoneksiView(k.getKode(), k.getNama(), k.getTipe(), k.getUrl(), k.getUsername(),
					k.getSecretRef(), k.getTimeoutMs(), k.getRetry(), "AKTIF", k.getVersi(), k.getDiubahOleh(),
					k.getDiubahPada(), terbaru == null ? null : terbaru.id(),
					terbaru == null ? null : terbaru.status(), terbaru == null ? null : terbaru.hasilUji(), d);
		}).toList();
	}

	@Transactional(readOnly = true)
	public AktifView aktif(String kode) {
		Koneksi k = ambil(kode);
		return new AktifView(k.getKode(), k.getNama(), k.getTipe(), k.getUrl(), k.getTimeoutMs(), k.getRetry(),
				k.getVersi());
	}

	@Transactional
	public DraftView buatDraft(String kode, DraftRequest req) {
		CurrentUser maker = KonfigurasiAkses.maker();
		Koneksi k = ambil(kode);
		KoneksiAktif sebelum = KoneksiAktif.dari(k);
		KoneksiAktif baru = new KoneksiAktif(k.getKode(), k.getTipe(), pilih(req.url(), sebelum.url()),
				pilih(req.username(), sebelum.username()), pilih(req.secretRef(), sebelum.secretRef()),
				req.timeoutMs() != null ? req.timeoutMs() : sebelum.timeoutMs(),
				req.retry() != null ? req.retry() : sebelum.retry(), sebelum.versi());
		List<String> salah = KoneksiValidator.periksa(baru, secretRefDiizinkan);
		if (!salah.isEmpty()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, String.join(" ", salah));
		}
		ObjectNode payload = snapshot(baru, k.getNama());
		payload.remove("versi");
		payload.put("catatan", req.catatan());
		KonfigurasiDraft draft = draftRepository.save(KonfigurasiDraft.baru(TipeKonfigurasi.KONEKSI, k.getKode(),
				mapper.writeValueAsString(payload), mapper.writeValueAsString(snapshot(sebelum, k.getNama())),
				maker.username(), req.catatan(), OffsetDateTime.now(clock)));
		auditService.catat(TipeKonfigurasi.KONEKSI.name(), k.getKode(), "DRAFT_DIBUAT", draft.getSebelum(),
				draft.getPayload());
		return DraftView.dari(draft, mapper);
	}

	/**
	 * Test koneksi draft (status DRAFT atau MENUNGGU_PERSETUJUAN) oleh maker atau approver. Panggilan jaringan berjalan di
	 * luar transaksi; hasil disimpan ke draft dan audit_trail sesudahnya.
	 */
	public HasilUji uji(Long draftId) {
		CurrentUser user = UserContext.get();
		if (user.isAnonymous() || !user.hasAnyRole(KonfigurasiAkses.MAKER, KonfigurasiAkses.APPROVER)) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Test koneksi membutuhkan role "
					+ KonfigurasiAkses.MAKER + " atau " + KonfigurasiAkses.APPROVER + ".");
		}
		KoneksiAktif spec = tx.execute(s -> dariDraft(ambilDraftTerbuka(draftId, false)));
		HasilUji hasil = tester.uji(spec);
		tx.executeWithoutResult(s -> {
			KonfigurasiDraft d = ambilDraftTerbuka(draftId, true);
			String json = mapper.writeValueAsString(hasil);
			d.setHasilUji(json);
			ObjectNode audit = (ObjectNode) mapper.readTree(json);
			audit.put("draftId", draftId);
			audit.put("url", spec.url());
			auditService.catat(TipeKonfigurasi.KONEKSI.name(), d.getReferensi(), "TEST_KONEKSI", null,
					mapper.writeValueAsString(audit));
		});
		return hasil;
	}

	/** Isi draft KONEKSI sebagai spesifikasi koneksi (versi = versi aktif saat draft dibuat). */
	KoneksiAktif dariDraft(KonfigurasiDraft d) {
		JsonNode p = mapper.readTree(d.getPayload());
		return new KoneksiAktif(d.getReferensi(), p.path("tipe").asString(), p.path("url").asString(),
				teks(p, "username"), teks(p, "secretRef"), p.path("timeoutMs").asInt(), p.path("retry").asInt(),
				p.path("versi").asInt(0));
	}

	ObjectNode snapshot(KoneksiAktif k, String nama) {
		ObjectNode n = mapper.createObjectNode();
		n.put("kode", k.kode());
		n.put("nama", nama);
		n.put("tipe", k.tipe());
		n.put("url", k.url());
		n.put("username", k.username());
		n.put("secretRef", k.secretRef());
		n.put("timeoutMs", k.timeoutMs());
		n.put("retry", k.retry());
		n.put("versi", k.versi());
		return n;
	}

	private KonfigurasiDraft ambilDraftTerbuka(Long id, boolean kunci) {
		KonfigurasiDraft d = (kunci ? draftRepository.findForUpdate(id) : draftRepository.findById(id))
			.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
					"Draft konfigurasi " + id + " tidak ditemukan."));
		if (d.getTipe() != TipeKonfigurasi.KONEKSI) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Draft " + id + " bukan draft KONEKSI.");
		}
		if (!TERBUKA.contains(d.getStatus())) {
			throw new ResponseStatusException(HttpStatus.CONFLICT,
					"Draft " + id + " berstatus " + d.getStatus() + "; test hanya untuk draft yang belum diputus.");
		}
		return d;
	}

	private Koneksi ambil(String kode) {
		return repository.findById(kode)
			.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
					"Koneksi " + kode + " tidak terdaftar di Connection Registry."));
	}

	private static String pilih(String baru, String lama) {
		return baru == null ? lama : (baru.isBlank() ? null : baru.strip());
	}

	private static String teks(JsonNode p, String field) {
		JsonNode n = p.get(field);
		return n == null || n.isNull() ? null : n.asString();
	}
}
