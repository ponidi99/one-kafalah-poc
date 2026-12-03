package id.co.pgi.onekafalah.klaim.app;

import id.co.pgi.onekafalah.klaim.infra.workflow.PersetujuanKlaimWorkflow;
import java.sql.Connection;
import java.util.List;
import javax.sql.DataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceUtils;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reset data demo (docs/02 §6): hapus process instance {@code persetujuanKlaim} dan semua data klaim, lalu isi ulang
 * {@code V2__seed.sql} (sertifikat migrasi SK/JKT/202411/000101 kembali AKTIF). Satu transaksi; tabel Flowable ACT_*
 * dan flyway_schema_history tidak di-truncate. Offset Kafka tidak diubah, jadi event lama tidak diputar ulang.
 */
@Service
public class ResetDemoService {

	private static final Logger log = LoggerFactory.getLogger(ResetDemoService.class);

	/** Semua tabel milik V1__schema.sql. Tambahkan tabel baru dari migrasi V3+ di sini. */
	static final List<String> TABEL = List.of("persetujuan_klaim", "klaim", "audit_trail", "outbox_event",
			"nomor_urut", "processed_event", "sertifikat_ref");
	static final String SEED = "db/migration/V2__seed.sql";

	private final DataSource dataSource;
	private final PersetujuanKlaimWorkflow workflow;
	private final AuditService auditService;

	public ResetDemoService(DataSource dataSource, PersetujuanKlaimWorkflow workflow, AuditService auditService) {
		this.dataSource = dataSource;
		this.workflow = workflow;
		this.auditService = auditService;
	}

	public record Hasil(int klaimDihapus, int sertifikatRefDihapus, int prosesFlowableDihapus) {
	}

	@Transactional
	public Hasil reset() {
		JdbcTemplate jdbc = new JdbcTemplate(dataSource);
		int klaim = jdbc.queryForObject("select count(*) from klaim", Integer.class);
		int sertifikat = jdbc.queryForObject("select count(*) from sertifikat_ref", Integer.class);
		int proses = workflow.hapusSemua("reset-demo");
		jdbc.execute("TRUNCATE TABLE " + String.join(", ", TABEL) + " RESTART IDENTITY CASCADE");
		Connection con = DataSourceUtils.getConnection(dataSource);
		try {
			ScriptUtils.executeSqlScript(con, new ClassPathResource(SEED));
		}
		finally {
			DataSourceUtils.releaseConnection(con, dataSource);
		}
		Hasil hasil = new Hasil(klaim, sertifikat, proses);
		auditService.catat("SISTEM", "reset-demo", "RESET_DEMO", null, hasil);
		log.warn("RESET DEMO: {} klaim, {} sertifikat_ref, {} proses Flowable dihapus; seed dimuat ulang", klaim,
				sertifikat, proses);
		return hasil;
	}
}
