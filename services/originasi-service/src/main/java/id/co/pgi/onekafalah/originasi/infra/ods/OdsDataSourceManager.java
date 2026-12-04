package id.co.pgi.onekafalah.originasi.infra.ods;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import id.co.pgi.onekafalah.originasi.app.ConnectionRegistryService;
import id.co.pgi.onekafalah.originasi.app.KonfigurasiService;
import id.co.pgi.onekafalah.originasi.domain.integrasi.IntegrasiGagalException;
import id.co.pgi.onekafalah.originasi.domain.koneksi.KoneksiAktif;
import id.co.pgi.onekafalah.originasi.domain.koneksi.KoneksiValidator;
import id.co.pgi.onekafalah.originasi.domain.konfigurasi.TipeKonfigurasi;
import id.co.pgi.onekafalah.originasi.infra.koneksi.SecretResolver;
import javax.sql.DataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Pool Hikari kecil untuk koneksi {@code ODS_SOURCE} aktif (docs/01 §6.3). Setiap pemakaian membandingkan koneksi aktif
 * di registry dengan koneksi pool saat ini; bila berbeda (approve draft baru) pool dibangun ulang dan pool lama ditutup,
 * tanpa restart. Approve di service ini juga langsung membangun ulang pool setelah commit.
 */
@Component
public class OdsDataSourceManager implements DisposableBean {

	private static final Logger log = LoggerFactory.getLogger(OdsDataSourceManager.class);
	public static final String KODE = "ODS_SOURCE";

	private final ConnectionRegistryService registry;
	private final SecretResolver secrets;
	private Pool aktif;

	public OdsDataSourceManager(ConnectionRegistryService registry, SecretResolver secrets) {
		this.registry = registry;
		this.secrets = secrets;
	}

	/** Pool beserta koneksi registry yang dipakai membangunnya. */
	public record Pool(KoneksiAktif koneksi, DataSource dataSource, String sumber) {
	}

	public synchronized Pool pool() {
		KoneksiAktif k = registry.aktif(KODE);
		if (aktif != null && aktif.koneksi().equals(k)) {
			return aktif;
		}
		String password = secrets.password(k.secretRef());
		if (password == null) {
			throw new IntegrasiGagalException(KODE, "Env var " + k.secretRef() + " untuk ODS tidak tersedia.");
		}
		HikariConfig c = new HikariConfig();
		c.setPoolName("ods-v" + k.versi());
		c.setJdbcUrl(k.url());
		c.setUsername(k.username());
		c.setPassword(password);
		c.setMaximumPoolSize(2);
		c.setMinimumIdle(0);
		c.setConnectionTimeout(Math.max(250, k.timeoutMs()));
		c.setValidationTimeout(Math.max(250, Math.min(k.timeoutMs(), 5000)));
		c.setIdleTimeout(60_000);
		c.setReadOnly(true);
		c.setInitializationFailTimeout(-1);
		Pool lama = aktif;
		aktif = new Pool(k, new HikariDataSource(c), KoneksiValidator.namaDatabase(k.url()));
		if (lama != null) {
			tutup(lama);
			log.info("Pool ODS dibangun ulang: {} (v{}) → {} (v{}), pool lama ditutup", lama.sumber(),
					lama.koneksi().versi(), aktif.sumber(), k.versi());
		}
		else {
			log.info("Pool ODS dibuat: {} (v{})", aktif.sumber(), k.versi());
		}
		return aktif;
	}

	/** Approve koneksi ODS di service ini: bangun ulang segera (registry sudah di-evict sebelum pool dibaca). */
	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
	public void onKonfigurasiDisetujui(KonfigurasiService.ConfigChanged event) {
		if (event.tipe() == TipeKonfigurasi.KONEKSI && KODE.equals(event.kode())) {
			registry.evict(KODE);
			try {
				pool();
			}
			catch (RuntimeException ex) {
				log.warn("Pool ODS belum bisa dibangun ulang: {}", ex.toString());
			}
		}
	}

	@Override
	public synchronized void destroy() {
		if (aktif != null) {
			tutup(aktif);
			aktif = null;
		}
	}

	private static void tutup(Pool p) {
		if (p.dataSource() instanceof HikariDataSource h) {
			h.close();
		}
	}
}
