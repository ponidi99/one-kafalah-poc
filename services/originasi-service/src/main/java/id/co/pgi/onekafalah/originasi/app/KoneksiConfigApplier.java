package id.co.pgi.onekafalah.originasi.app;

import id.co.pgi.onekafalah.originasi.domain.koneksi.Koneksi;
import id.co.pgi.onekafalah.originasi.domain.koneksi.KoneksiAktif;
import id.co.pgi.onekafalah.originasi.domain.koneksi.KoneksiRiwayat;
import id.co.pgi.onekafalah.originasi.domain.konfigurasi.KonfigurasiDraft;
import id.co.pgi.onekafalah.originasi.domain.konfigurasi.TipeKonfigurasi;
import id.co.pgi.onekafalah.originasi.infra.persistence.KoneksiRepository;
import id.co.pgi.onekafalah.originasi.infra.persistence.KoneksiRiwayatRepository;
import java.time.Duration;
import java.time.OffsetDateTime;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Approve draft KONEKSI: hanya bila test terakhir sukses dan berumur ≤ 10 menit (selain itu 409). Versi lama disimpan di
 * connection_registry_riwayat, baris registry diperbarui (versi + 1). Cache dikosongkan setelah commit lewat event
 * {@link KonfigurasiService.ConfigChanged}.
 */
@Component
public class KoneksiConfigApplier implements ConfigApplier {

	/** Hasil test yang lebih tua dari ini tidak berlaku untuk approve (services/originasi-service/CLAUDE.md). */
	static final Duration UMUR_MAKS_UJI = Duration.ofMinutes(10);

	private final KoneksiRepository repository;
	private final KoneksiRiwayatRepository riwayatRepository;
	private final KoneksiService koneksiService;
	private final JsonMapper mapper;

	public KoneksiConfigApplier(KoneksiRepository repository, KoneksiRiwayatRepository riwayatRepository,
			KoneksiService koneksiService, JsonMapper mapper) {
		this.repository = repository;
		this.riwayatRepository = riwayatRepository;
		this.koneksiService = koneksiService;
		this.mapper = mapper;
	}

	@Override
	public TipeKonfigurasi tipe() {
		return TipeKonfigurasi.KONEKSI;
	}

	@Override
	public Hasil terapkan(KonfigurasiDraft draft, String disetujuiOleh, OffsetDateTime waktu) {
		JsonNode uji = draft.getHasilUji() == null ? null : mapper.readTree(draft.getHasilUji());
		if (uji == null || !uji.path("sukses").asBoolean(false)) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Draft koneksi " + draft.getId()
					+ " hanya bisa disetujui bila test koneksi terakhir SUKSES"
					+ (uji == null ? " (belum pernah dites)." : " (terakhir: " + uji.path("pesan").asString("") + ")."));
		}
		OffsetDateTime diuji = uji.hasNonNull("diujiPada") ? OffsetDateTime.parse(uji.get("diujiPada").asString())
				: null;
		if (diuji == null || diuji.plus(UMUR_MAKS_UJI).isBefore(waktu)) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Test koneksi draft " + draft.getId()
					+ " sudah lebih dari " + UMUR_MAKS_UJI.toMinutes() + " menit; ulangi test sebelum approve.");
		}
		Koneksi k = repository.findById(draft.getReferensi())
			.orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT,
					"Koneksi " + draft.getReferensi() + " tidak terdaftar."));
		String sebelum = mapper.writeValueAsString(koneksiService.snapshot(KoneksiAktif.dari(k), k.getNama()));
		riwayatRepository.save(new KoneksiRiwayat(k.getKode(), k.getVersi(), sebelum, waktu));
		k.terapkan(koneksiService.dariDraft(draft), disetujuiOleh, waktu);
		repository.save(k);
		String sesudah = mapper.writeValueAsString(koneksiService.snapshot(KoneksiAktif.dari(k), k.getNama()));
		return new Hasil(k.getKode(), k.getVersi(), sebelum, sesudah);
	}
}
