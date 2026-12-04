package id.co.pgi.onekafalah.originasi.infra.ods;

import id.co.pgi.onekafalah.originasi.app.IntegrationLogService;
import id.co.pgi.onekafalah.originasi.domain.integrasi.IntegrasiGagalException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * Membaca data nasabah existing dari ODS aktif (docs/02 §1 "Lain-lain"). {@code sumber} = nama database koneksi
 * {@code ODS_SOURCE} yang dipakai. Setiap percobaan ditulis ke integration_log; retry dari registry.
 */
@Component
public class OdsReader {

	private static final Logger log = LoggerFactory.getLogger(OdsReader.class);
	static final String SQL = "select nik, nama, produk, nomor_sertifikat, outstanding, kolektibilitas, asal_data "
			+ "from nasabah_existing where (?::varchar is null or nik = ?) order by nik";

	private final OdsDataSourceManager manager;
	private final IntegrationLogService integrationLog;
	private final JsonMapper mapper;

	public OdsReader(OdsDataSourceManager manager, IntegrationLogService integrationLog, JsonMapper mapper) {
		this.manager = manager;
		this.integrationLog = integrationLog;
		this.mapper = mapper;
	}

	public record Nasabah(String nik, String nama, String produk, String nomorSertifikat, BigDecimal outstanding,
			int kolektibilitas, String asalData) {
	}

	public record Hasil(String sumber, List<Nasabah> data) {
	}

	public Hasil cari(String nik) {
		OdsDataSourceManager.Pool pool = manager.pool();
		JdbcTemplate jdbc = new JdbcTemplate(pool.dataSource());
		jdbc.setQueryTimeout(Math.max(1, (pool.koneksi().timeoutMs() + 999) / 1000));
		String req = mapper.writeValueAsString(mapper.createObjectNode().put("nik", nik));
		int maks = 1 + Math.max(0, pool.koneksi().retry());
		String alasan = "";
		for (int percobaan = 1; percobaan <= maks; percobaan++) {
			long mulai = System.nanoTime();
			try {
				List<Nasabah> data = jdbc.query(SQL,
						(rs, i) -> new Nasabah(rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4),
								rs.getBigDecimal(5).setScale(0, RoundingMode.HALF_UP), rs.getInt(6), rs.getString(7)),
						nik, nik);
				catat(pool, req, mapper.createObjectNode().put("sumber", pool.sumber()).put("jumlah", data.size())
					.toString(), true, mulai);
				return new Hasil(pool.sumber(), data);
			}
			catch (DataAccessException ex) {
				alasan = ex.getMostSpecificCause().toString();
				catat(pool, req, mapper.createObjectNode().put("error", alasan).toString(), false, mulai);
				log.warn("Query ODS {} gagal (percobaan {}/{}): {}", pool.sumber(), percobaan, maks, alasan);
			}
		}
		throw new IntegrasiGagalException(OdsDataSourceManager.KODE,
				"ODS " + pool.sumber() + " tidak dapat dibaca: " + alasan);
	}

	private void catat(OdsDataSourceManager.Pool pool, String req, String resp, boolean sukses, long mulai) {
		try {
			integrationLog.catat(new IntegrationLogService.Panggilan(OdsDataSourceManager.KODE, pool.koneksi().url(),
					"SQL", req, resp, null, sukses, (System.nanoTime() - mulai) / 1_000_000));
		}
		catch (RuntimeException ex) {
			log.error("Gagal menulis integration_log ODS", ex);
		}
	}
}
