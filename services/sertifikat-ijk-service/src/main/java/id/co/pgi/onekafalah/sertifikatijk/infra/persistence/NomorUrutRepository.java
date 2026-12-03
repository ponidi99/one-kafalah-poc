package id.co.pgi.onekafalah.sertifikatijk.infra.persistence;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Sequence nomor per prefix di tabel {@code nomor_urut}. Baris prefix dikunci {@code SELECT … FOR UPDATE} sampai
 * transaksi pemanggil selesai, jadi dua penerbitan bersamaan tidak pernah mendapat nomor yang sama dan nomor tidak
 * "terpakai" bila transaksi bayar di-rollback.
 */
@Repository
public class NomorUrutRepository {

	private final JdbcTemplate jdbc;

	public NomorUrutRepository(JdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	/** @return nomor urut berikutnya (mulai 1) untuk prefix ini; wajib dipanggil di dalam transaksi */
	@Transactional(propagation = Propagation.MANDATORY)
	public long berikutnya(String prefix) {
		jdbc.update("insert into nomor_urut (prefix, terakhir) values (?, 0) on conflict (prefix) do nothing", prefix);
		Long terakhir = jdbc.queryForObject("select terakhir from nomor_urut where prefix = ? for update", Long.class,
				prefix);
		long baru = (terakhir == null ? 0 : terakhir) + 1;
		jdbc.update("update nomor_urut set terakhir = ? where prefix = ?", baru, prefix);
		return baru;
	}
}
