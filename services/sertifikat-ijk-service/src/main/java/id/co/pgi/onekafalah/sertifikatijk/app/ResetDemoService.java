package id.co.pgi.onekafalah.sertifikatijk.app;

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
 * Reset data demo (docs/02 §6): hapus tagihan, sertifikat, outbox, nomor urut dan processed_event, lalu isi ulang
 * {@code V2__seed.sql} (sertifikat migrasi SK/JKT/202411/000101) + data seed dari V3 (mitra/nomor PKS sertifikat
 * migrasi). Satu transaksi; offset Kafka tidak diubah, jadi event lama tidak diputar ulang.
 */
@Service
public class ResetDemoService {

	private static final Logger log = LoggerFactory.getLogger(ResetDemoService.class);

	/** Semua tabel milik V1__schema.sql. Tambahkan tabel baru dari migrasi V3+ di sini. */
	static final List<String> TABEL = List.of("tagihan_ijk", "sertifikat", "nomor_urut", "outbox_event",
			"processed_event");
	static final String SEED = "db/migration/V2__seed.sql";
	/** Bagian data dari V3__sertifikat_mitra.sql (V3 juga berisi ALTER TABLE, jadi tidak bisa dijalankan ulang). */
	static final String SEED_V3 = "UPDATE sertifikat SET nomor_pks = 'PKS-001', "
			+ "nama_mitra = 'Bank Syariah Nusantara (dummy)' WHERE nomor = 'SK/JKT/202411/000101'";

	private final DataSource dataSource;

	public ResetDemoService(DataSource dataSource) {
		this.dataSource = dataSource;
	}

	public record Hasil(int tagihanDihapus, int sertifikatDihapus) {
	}

	@Transactional
	public Hasil reset() {
		JdbcTemplate jdbc = new JdbcTemplate(dataSource);
		int tagihan = jdbc.queryForObject("select count(*) from tagihan_ijk", Integer.class);
		int sertifikat = jdbc.queryForObject("select count(*) from sertifikat", Integer.class);
		jdbc.execute("TRUNCATE TABLE " + String.join(", ", TABEL) + " RESTART IDENTITY CASCADE");
		Connection con = DataSourceUtils.getConnection(dataSource);
		try {
			ScriptUtils.executeSqlScript(con, new ClassPathResource(SEED));
		}
		finally {
			DataSourceUtils.releaseConnection(con, dataSource);
		}
		jdbc.update(SEED_V3);
		log.warn("RESET DEMO: {} tagihan, {} sertifikat dihapus; seed dimuat ulang", tagihan, sertifikat);
		return new Hasil(tagihan, sertifikat);
	}
}
