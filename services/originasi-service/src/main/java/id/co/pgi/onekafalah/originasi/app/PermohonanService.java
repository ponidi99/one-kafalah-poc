package id.co.pgi.onekafalah.originasi.app;

import id.co.pgi.onekafalah.originasi.domain.matriks.LevelKewenangan;
import id.co.pgi.onekafalah.originasi.domain.permohonan.AsalData;
import id.co.pgi.onekafalah.originasi.domain.permohonan.BlacklistHit;
import id.co.pgi.onekafalah.originasi.domain.permohonan.HasilRule;
import id.co.pgi.onekafalah.originasi.domain.permohonan.Kanal;
import id.co.pgi.onekafalah.originasi.domain.permohonan.KeputusanRules;
import id.co.pgi.onekafalah.originasi.domain.permohonan.Permohonan;
import id.co.pgi.onekafalah.originasi.domain.permohonan.PermohonanFakta;
import id.co.pgi.onekafalah.originasi.domain.permohonan.SisaUcl;
import id.co.pgi.onekafalah.originasi.domain.permohonan.StatusPermohonan;
import id.co.pgi.onekafalah.originasi.domain.persetujuan.Keputusan;
import id.co.pgi.onekafalah.originasi.domain.persetujuan.Persetujuan;
import id.co.pgi.onekafalah.originasi.domain.pks.Mitra;
import id.co.pgi.onekafalah.originasi.domain.pks.Pks;
import id.co.pgi.onekafalah.originasi.domain.pks.PksParams;
import id.co.pgi.onekafalah.originasi.infra.ifgid.IfgIdClient;
import id.co.pgi.onekafalah.originasi.infra.ijk.SertifikatIjkClient.HitungResponse;
import id.co.pgi.onekafalah.originasi.infra.persistence.BlacklistShsRepository;
import id.co.pgi.onekafalah.originasi.infra.persistence.NomorUrutRepository;
import id.co.pgi.onekafalah.originasi.infra.persistence.PermohonanRepository;
import id.co.pgi.onekafalah.originasi.infra.persistence.PersetujuanRepository;
import id.co.pgi.onekafalah.originasi.infra.persistence.PksRepository;
import id.co.pgi.onekafalah.originasi.infra.rules.PermohonanRulesEngine;
import id.co.pgi.onekafalah.originasi.infra.security.CurrentUser;
import id.co.pgi.onekafalah.originasi.infra.security.UserContext;
import id.co.pgi.onekafalah.originasi.infra.workflow.PersetujuanWorkflow;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * Submit permohonan penjaminan (docs/01 §4 UC1 langkah 3): hitung IJK → CIF dari IFG ID → Drools R01–R06 →
 * status DITOLAK_SISTEM / DISETUJUI (CAC) / MENUNGGU_PERSETUJUAN (CBC → proses Flowable {@code persetujuanPenjaminan}
 * dengan levels dari matriks aktif). Panggilan HTTP dilakukan di luar transaksi DB; rules, penomoran, simpan, start
 * proses, audit dan outbox {@code penjaminan.disetujui} dalam satu transaksi.
 */
@Service
public class PermohonanService {

	private static final Logger log = LoggerFactory.getLogger(PermohonanService.class);
	public static final String TOPIC_PENJAMINAN_DISETUJUI = "penjaminan.disetujui";
	static final List<StatusPermohonan> PAKAI_UCL = List.of(StatusPermohonan.DISETUJUI,
			StatusPermohonan.MENUNGGU_PERSETUJUAN);

	private final PksService pksService;
	private final PksRepository pksRepository;
	private final PreviewPermohonanService previewService;
	private final IfgIdClient ifgIdClient;
	private final PermohonanRulesEngine rulesEngine;
	private final PermohonanRepository permohonanRepository;
	private final BlacklistShsRepository blacklistRepository;
	private final NomorUrutRepository nomorUrut;
	private final AuditService auditService;
	private final OutboxWriter outboxWriter;
	private final MatriksService matriksService;
	private final PersetujuanWorkflow workflow;
	private final PersetujuanRepository persetujuanRepository;
	private final TransactionTemplate tx;
	private final JsonMapper mapper;
	private final Clock clock;

	public PermohonanService(PksService pksService, PksRepository pksRepository,
			PreviewPermohonanService previewService, IfgIdClient ifgIdClient, PermohonanRulesEngine rulesEngine,
			PermohonanRepository permohonanRepository, BlacklistShsRepository blacklistRepository,
			NomorUrutRepository nomorUrut, AuditService auditService, OutboxWriter outboxWriter,
			MatriksService matriksService, PersetujuanWorkflow workflow, PersetujuanRepository persetujuanRepository,
			TransactionTemplate tx, JsonMapper mapper, Clock clock) {
		this.pksService = pksService;
		this.pksRepository = pksRepository;
		this.previewService = previewService;
		this.ifgIdClient = ifgIdClient;
		this.rulesEngine = rulesEngine;
		this.permohonanRepository = permohonanRepository;
		this.blacklistRepository = blacklistRepository;
		this.nomorUrut = nomorUrut;
		this.auditService = auditService;
		this.outboxWriter = outboxWriter;
		this.matriksService = matriksService;
		this.workflow = workflow;
		this.persetujuanRepository = persetujuanRepository;
		this.tx = tx;
		this.mapper = mapper;
		this.clock = clock;
	}

	public record SubmitInput(Long pksId, String nik, String namaTerjamin, BigDecimal plafond, Integer tenorBulan,
			BigDecimal marginPerTahun, LocalDate tanggalAkad, AsalData asalData, String kodeCabang) {
	}

	public record PermohonanView(Long id, String nomor, StatusPermohonan status, String jenis, Kanal kanal, Long pksId,
			Integer pksVersi, Long pksVersiId, String kodeCabang, AsalData asalData, String nik, String namaTerjamin,
			String cif, String cifSumber, BigDecimal plafond, Integer tenorBulan, BigDecimal marginPerTahun,
			LocalDate tanggalAkad, BigDecimal nilaiPenjaminan, BigDecimal ijk, BigDecimal biayaMeterai,
			BigDecimal biayaAdministrasi, BigDecimal serviceCharge, List<HasilRule> hasilRules, String dibuatOleh,
			OffsetDateTime dibuatPada, List<PersetujuanView> riwayatPersetujuan) {
	}

	/** Satu keputusan level persetujuan (riwayat di detail permohonan). */
	public record PersetujuanView(Integer level, String jabatan, Keputusan keputusan, String catatan,
			String diputusOleh, OffsetDateTime diputusPada) {

		static PersetujuanView dari(Persetujuan p) {
			return new PersetujuanView(p.getLevel(), p.getJabatan(), p.getKeputusan(), p.getCatatan(),
					p.getDiputusOleh(), p.getDiputusPada());
		}
	}

	/** Submit dari portal (pengguna = header X-User). */
	public PermohonanView submitWeb(SubmitInput in) {
		CurrentUser user = UserContext.get();
		if (user.isAnonymous()) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Header X-User wajib diisi.");
		}
		return submit(in, Kanal.WEB, null);
	}

	/** Submit H2H: mitra dari {@code X-API-Key}; PKS harus milik mitra tersebut. Pengguna dicatat {@code h2h.<MITRA>}. */
	public PermohonanView submitH2h(SubmitInput in, Mitra mitra) {
		UserContext.set(new CurrentUser("h2h." + mitra.getKode().toLowerCase(), java.util.Set.of("H2H")));
		return submit(in, Kanal.H2H, mitra);
	}

	private PermohonanView submit(SubmitInput in, Kanal kanal, Mitra mitraH2h) {
		Pks pks = pksRepository.findWithMitraProduk(in.pksId())
			.orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "PKS " + in.pksId() + " tidak ditemukan."));
		if (mitraH2h != null && !mitraH2h.getId().equals(pks.getMitra().getId())) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN,
					"PKS " + pks.getNomorPks() + " bukan milik mitra " + mitraH2h.getKode() + ".");
		}
		PksService.PksAktif aktif = pksService.aktif(in.pksId());
		PksParams params = previewService.params(aktif);

		// 1. Hitung IJK (sertifikat-ijk) dan 2. CIF dari IFG ID – di luar transaksi DB.
		HitungResponse ijk = previewService.hitung(aktif, params, new PreviewPermohonanService.PreviewInput(
				in.pksId(), in.plafond(), in.tenorBulan(), in.marginPerTahun()));
		IfgIdClient.CifResult cif = ifgIdClient.buatCif(in.nik(), in.namaTerjamin());

		// 3. Rules + simpan dalam satu transaksi (sisa UCL dibaca di transaksi yang sama dengan simpan).
		String pengguna = UserContext.get().username();
		Permohonan disimpan = tx.execute(status -> simpan(in, kanal, pks, aktif, params, ijk, cif, pengguna));
		log.info("Permohonan {} {} jenis {} (CIF {})", disimpan.getNomor(), disimpan.getStatus(), disimpan.getJenis(),
				disimpan.getCif());
		return view(disimpan, aktif.versi());
	}

	private Permohonan simpan(SubmitInput in, Kanal kanal, Pks pks, PksService.PksAktif aktif, PksParams params,
			HitungResponse ijk, IfgIdClient.CifResult cif, String pengguna) {
		BigDecimal terpakai = permohonanRepository.totalNilaiPenjaminan(pks.getId(), PAKAI_UCL);
		BlacklistHit blacklist = blacklistRepository.findById(in.nik())
			.map(b -> new BlacklistHit(b.getNik(), b.getSaldoShs()))
			.orElse(null);
		KeputusanRules keputusan = rulesEngine.evaluasi(
				new PermohonanFakta(in.nik(), in.plafond(), in.tenorBulan(), ijk.nilaiPenjaminan(), in.tanggalAkad(),
						pks.isAktif(), pks.getTanggalAwal(), pks.getTanggalAkhir()),
				params, new SisaUcl(params.uclKuota().subtract(terpakai)), blacklist);

		StatusPermohonan status;
		List<LevelKewenangan> levels = List.of();
		if (!keputusan.lulusSemua()) {
			status = StatusPermohonan.DITOLAK_SISTEM;
		}
		else if ("CAC".equals(keputusan.getJenis())) {
			status = StatusPermohonan.DISETUJUI;
		}
		else {
			// CBC: level dari matriks PENJAMINAN aktif saat ini (docs/01 §6.2), dibekukan di variabel proses.
			levels = matriksService.levels("PENJAMINAN", ijk.nilaiPenjaminan());
			if (levels.isEmpty()) {
				log.warn("Matriks PENJAMINAN tidak mensyaratkan level untuk nilai {} → disetujui tanpa persetujuan",
						ijk.nilaiPenjaminan());
				status = StatusPermohonan.DISETUJUI;
			}
			else {
				status = StatusPermohonan.MENUNGGU_PERSETUJUAN;
			}
		}

		OffsetDateTime sekarang = OffsetDateTime.now(clock);
		String kodeCabang = in.kodeCabang().trim().toUpperCase();
		String prefix = "PRM/" + kodeCabang + "/" + sekarang.getYear();
		String nomor = prefix + "/" + String.format("%06d", nomorUrut.berikutnya(prefix));

		Permohonan p = permohonanRepository.save(Permohonan.baru(new Permohonan.Data(nomor, pks.getId(),
				aktif.pksVersiId(), kanal, keputusan.getJenis(), kodeCabang, in.asalData(), in.nik(), in.namaTerjamin(),
				cif.cif(), cif.sumber(), in.plafond(), in.tenorBulan(), in.marginPerTahun(), in.tanggalAkad(),
				ijk.nilaiPenjaminan(), ijk.ijk(), ijk.biayaMeterai(), ijk.biayaAdministrasi(), ijk.serviceCharge(),
				mapper.writeValueAsString(keputusan.getHasil()), status, pengguna, sekarang)));
		if (status == StatusPermohonan.MENUNGGU_PERSETUJUAN) {
			String pid = workflow.mulai(p.getId(), nomor, p.getNilaiPenjaminan(), levels);
			p.mulaiPersetujuan(pid, sekarang);
			p = permohonanRepository.save(p);
			log.info("Permohonan {} CBC → proses {} dengan level {}", nomor, pid,
					levels.stream().map(l -> l.level() + ":" + l.jabatan()).toList());
		}

		Map<String, Object> sesudah = new LinkedHashMap<>();
		sesudah.put("nomor", nomor);
		sesudah.put("status", status);
		sesudah.put("jenis", keputusan.getJenis());
		sesudah.put("pksVersi", aktif.versi());
		sesudah.put("cif", cif.cif());
		sesudah.put("hasilRules", keputusan.getHasil());
		if (!levels.isEmpty()) {
			sesudah.put("levels", levels);
			sesudah.put("processInstanceId", p.getProcessInstanceId());
		}
		auditService.catat("PERMOHONAN", String.valueOf(p.getId()), "SUBMIT", null, mapper.writeValueAsString(sesudah));

		if (status == StatusPermohonan.DISETUJUI) {
			outboxWriter.tulis(TOPIC_PENJAMINAN_DISETUJUI, String.valueOf(p.getId()), "PenjaminanDisetujui",
					PenjaminanDisetujui.dari(p, aktif.versi(), params));
		}
		return p;
	}

	/** Isi event {@code penjaminan.disetujui} (docs/02 §4). */
	public record PenjaminanDisetujui(Long permohonanId, String nomorPermohonan, Long pksId, Integer pksVersi,
			String jenis, String kodeCabang, AsalData asalData, Terjamin terjamin, BigDecimal plafond,
			Integer tenorBulan, BigDecimal coverage, BigDecimal nilaiPenjaminan, BigDecimal ijk,
			BigDecimal biayaMeterai, BigDecimal biayaAdministrasi, LocalDate tanggalMulai, LocalDate tanggalAkhir,
			String formatNomorSertifikat, KlaimParams klaimParams) {

		public record Terjamin(String nik, String nama, String cif) {
		}

		public record KlaimParams(Integer minKolektibilitasKlaim, Integer minHariTunggakanKlaim,
				Integer daluwarsaKlaimHari, String formatNomorSkKlaim) {
		}

		public static PenjaminanDisetujui dari(Permohonan p, Integer pksVersi, PksParams params) {
			return new PenjaminanDisetujui(p.getId(), p.getNomor(), p.getPksId(), pksVersi, p.getJenis(),
					p.getKodeCabang(), p.getAsalData(), new Terjamin(p.getNik(), p.getNamaTerjamin(), p.getCif()),
					utuh(p.getPlafond()), p.getTenorBulan(), params.coverage(), utuh(p.getNilaiPenjaminan()),
					utuh(p.getIjk()), utuh(p.getBiayaMeterai()), utuh(p.getBiayaAdministrasi()), p.getTanggalAkad(),
					p.getTanggalAkad().plusMonths(p.getTenorBulan()), params.formatNomorSertifikat(),
					new KlaimParams(params.minKolektibilitasKlaim(), params.minHariTunggakanKlaim(),
							params.daluwarsaKlaimHari(), params.formatNomorSkKlaim()));
		}
	}

	@Transactional(readOnly = true)
	public List<PermohonanView> daftar(StatusPermohonan status) {
		List<Permohonan> rows = status == null ? permohonanRepository.findAllByOrderByIdDesc()
				: permohonanRepository.findByStatusOrderByIdDesc(status);
		return rows.stream().map(p -> view(p, null)).toList();
	}

	@Transactional(readOnly = true)
	public PermohonanView detail(Long id) {
		return permohonanRepository.findById(id)
			.map(p -> view(p, null, persetujuanRepository.findByPermohonanIdOrderByIdAsc(p.getId()).stream()
				.map(PersetujuanView::dari)
				.toList()))
			.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Permohonan " + id + " tidak ditemukan."));
	}

	private PermohonanView view(Permohonan p, Integer pksVersi) {
		return view(p, pksVersi, List.of());
	}

	private PermohonanView view(Permohonan p, Integer pksVersi, List<PersetujuanView> riwayat) {
		Integer versi = pksVersi != null ? pksVersi : pksService.versiDari(p.getPksVersiId());
		List<HasilRule> rules = p.getHasilRules() == null ? List.of()
				: mapper.readValue(p.getHasilRules(), new TypeReference<List<HasilRule>>() {
				});
		return new PermohonanView(p.getId(), p.getNomor(), p.getStatus(), p.getJenis(), p.getKanal(), p.getPksId(),
				versi, p.getPksVersiId(), p.getKodeCabang(), p.getAsalData(), p.getNik(), p.getNamaTerjamin(), p.getCif(),
				p.getCifSumber(), utuh(p.getPlafond()), p.getTenorBulan(), p.getMarginPerTahun(), p.getTanggalAkad(),
				utuh(p.getNilaiPenjaminan()), utuh(p.getIjk()), utuh(p.getBiayaMeterai()),
				utuh(p.getBiayaAdministrasi()), utuh(p.getServiceCharge()), rules, p.getDibuatOleh(), p.getDibuatPada(),
				riwayat);
	}

	/** Kolom numeric(19,2) → tampil tanpa ".00" (nilai sudah rupiah utuh), sama dengan respons submit. */
	static BigDecimal utuh(BigDecimal v) {
		if (v == null) {
			return null;
		}
		BigDecimal s = v.stripTrailingZeros();
		return s.scale() < 0 ? s.setScale(0) : s;
	}
}
