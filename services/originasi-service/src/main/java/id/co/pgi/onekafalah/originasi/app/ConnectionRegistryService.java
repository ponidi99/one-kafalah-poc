package id.co.pgi.onekafalah.originasi.app;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import id.co.pgi.onekafalah.originasi.domain.koneksi.KoneksiAktif;
import id.co.pgi.onekafalah.originasi.domain.konfigurasi.TipeKonfigurasi;
import id.co.pgi.onekafalah.originasi.infra.persistence.KoneksiRepository;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.server.ResponseStatusException;

/**
 * Koneksi aktif Connection Registry untuk client runtime (docs/01 §6.3), di-cache Caffeine per kode. Cache dikosongkan
 * saat draft KONEKSI di-approve (setelah commit) dan saat menerima {@code config.changed} tipe KONEKSI, sehingga
 * panggilan berikutnya langsung memakai URL/timeout/retry baru tanpa restart. TTL hanya jaring pengaman.
 */
@Component
public class ConnectionRegistryService {

	private static final Logger log = LoggerFactory.getLogger(ConnectionRegistryService.class);
	static final Duration TTL = Duration.ofMinutes(10);

	private final KoneksiRepository repository;
	private final Cache<String, KoneksiAktif> cache = Caffeine.newBuilder().maximumSize(50).expireAfterWrite(TTL).build();

	public ConnectionRegistryService(KoneksiRepository repository) {
		this.repository = repository;
	}

	/** @throws ResponseStatusException 409 bila kode tidak terdaftar */
	public KoneksiAktif aktif(String kode) {
		return cache.get(kode, k -> repository.findById(k)
			.map(KoneksiAktif::dari)
			.orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT,
					"Koneksi " + k + " tidak terdaftar di Connection Registry.")));
	}

	public void evict(String kode) {
		cache.invalidate(kode);
		log.info("Cache Connection Registry {} dikosongkan", kode);
	}

	/** Approve draft di service ini: evict setelah commit agar pembacaan berikutnya melihat baris baru. */
	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
	public void onKonfigurasiDisetujui(KonfigurasiService.ConfigChanged event) {
		if (event.tipe() == TipeKonfigurasi.KONEKSI) {
			evict(event.kode());
		}
	}
}
