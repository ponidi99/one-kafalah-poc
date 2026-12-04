package id.co.pgi.onekafalah.originasi.app;

import id.co.pgi.onekafalah.originasi.domain.konfigurasi.TipeKonfigurasi;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.List;
import javax.sql.DataSource;
import org.flowable.engine.HistoryService;
import org.flowable.engine.RuntimeService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceUtils;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reset data demo (docs/02 §6): hapus process instance Flowable dan semua data originasi, lalu isi ulang dengan
 * {@code V2__seed.sql} – PKS, matriks dan Connection Registry kembali ke versi seed (versi 1). Setelah itu
 * {@code config.changed} diterbitkan (outbox) untuk setiap konfigurasi agar cache service lain bersih; cache lokal
 * di-evict setelah commit lewat event aplikasi yang sama dengan approve.
 * <p>
 * {@code permohonan.id} tidak diulang dari 1 (sequence dilanjutkan) karena menjadi kunci di service lain.
 * <p>
 * Satu transaksi: bila apa pun gagal, data tidak berubah. Tabel Flowable (ACT_*) dan flyway_schema_history tidak
 * di-truncate; definisi proses tetap ter-deploy.
 */
@Service
public class ResetDemoService {

	private static final Logger log = LoggerFactory.getLogger(ResetDemoService.class);

	/** Semua tabel milik V1__schema.sql. Tambahkan tabel baru dari migrasi V3+ di sini. */
	static final List<String> TABEL = List.of("persetujuan", "permohonan", "audit_trail", "integration_log",
			"outbox_event", "nomor_urut", "konfigurasi_draft", "connection_registry_riwayat", "connection_registry",
			"matriks_kewenangan", "pks_versi", "pks", "produk", "mitra", "blacklist_shs");
	static final String SEED = "db/migration/V2__seed.sql";

	private final DataSource dataSource;
	private final RuntimeService runtimeService;
	private final HistoryService historyService;
	private final OutboxWriter outboxWriter;
	private final AuditService auditService;
	private final ApplicationEventPublisher events;

	public ResetDemoService(DataSource dataSource, RuntimeService runtimeService, HistoryService historyService,
			OutboxWriter outboxWriter, AuditService auditService, ApplicationEventPublisher events) {
		this.dataSource = dataSource;
		this.runtimeService = runtimeService;
		this.historyService = historyService;
		this.outboxWriter = outboxWriter;
		this.auditService = auditService;
		this.events = events;
	}

	public record Hasil(int permohonanDihapus, int prosesFlowableDihapus, List<String> configChanged) {
	}

	@Transactional
	public Hasil reset() {
		JdbcTemplate jdbc = new JdbcTemplate(dataSource);
		Integer permohonan = jdbc.queryForObject("select count(*) from permohonan", Integer.class);

		int proses = 0;
		for (var pi : runtimeService.createProcessInstanceQuery().list()) {
			runtimeService.deleteProcessInstance(pi.getId(), "reset-demo");
			proses++;
		}
		for (var hpi : historyService.createHistoricProcessInstanceQuery().list()) {
			historyService.deleteHistoricProcessInstance(hpi.getId());
		}

		// permohonan.id dipakai service lain sebagai kunci (tagihan per permohonanId) → jangan dipakai ulang setelah
		// reset, walau service lain belum di-reset. Nomor PRM tetap mulai dari 000001 (nomor_urut dikosongkan).
		Long idTerakhir = jdbc.queryForObject("select last_value from permohonan_id_seq", Long.class);
		jdbc.execute("TRUNCATE TABLE " + String.join(", ", TABEL) + " RESTART IDENTITY CASCADE");
		jdbc.queryForObject("select setval('permohonan_id_seq', ?, true)", Long.class, idTerakhir);
		Connection con = DataSourceUtils.getConnection(dataSource);
		try {
			ScriptUtils.executeSqlScript(con, new ClassPathResource(SEED));
		}
		finally {
			DataSourceUtils.releaseConnection(con, dataSource);
		}

		List<KonfigurasiService.ConfigChanged> changed = new ArrayList<>();
		jdbc.query("select pks_id, versi from pks_versi where status = 'AKTIF' order by pks_id",
				(rs, i) -> changed.add(new KonfigurasiService.ConfigChanged(TipeKonfigurasi.PKS,
						String.valueOf(rs.getLong(1)), rs.getInt(2))));
		jdbc.query("select proses, max(versi) from matriks_kewenangan where status = 'AKTIF' group by proses "
				+ "order by proses", (rs, i) -> changed.add(new KonfigurasiService.ConfigChanged(
						TipeKonfigurasi.MATRIKS, rs.getString(1), rs.getInt(2))));
		jdbc.query("select kode, versi from connection_registry order by kode",
				(rs, i) -> changed.add(new KonfigurasiService.ConfigChanged(TipeKonfigurasi.KONEKSI, rs.getString(1),
						rs.getInt(2))));
		for (KonfigurasiService.ConfigChanged c : changed) {
			outboxWriter.tulis(OutboxWriter.TOPIC_CONFIG_CHANGED, c.tipe() + ":" + c.kode(), "ConfigChanged", c);
			events.publishEvent(c);
		}
		List<String> kunci = changed.stream().map(c -> c.tipe() + ":" + c.kode()).toList();
		auditService.catat("SISTEM", "reset-demo", "RESET_DEMO", null,
				"{\"permohonanDihapus\":" + permohonan + ",\"prosesFlowableDihapus\":" + proses + "}");
		log.warn("RESET DEMO: {} permohonan, {} proses Flowable dihapus; konfigurasi kembali ke seed {}", permohonan,
				proses, kunci);
		return new Hasil(permohonan == null ? 0 : permohonan, proses, kunci);
	}
}
