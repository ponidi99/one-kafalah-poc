package id.co.pgi.onekafalah.originasi.infra.persistence;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Nomor urut per prefix (tabel {@code nomor_urut}). Upsert atomik: baris prefix dikunci sampai transaksi pemanggil
 * selesai, jadi dua submit bersamaan tidak mendapat nomor sama.
 */
@Repository
public class NomorUrutRepository {

	private final JdbcTemplate jdbc;

	public NomorUrutRepository(JdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	public long berikutnya(String prefix) {
		Long n = jdbc.queryForObject("""
				INSERT INTO nomor_urut (prefix, terakhir) VALUES (?, 1)
				ON CONFLICT (prefix) DO UPDATE SET terakhir = nomor_urut.terakhir + 1
				RETURNING terakhir""", Long.class, prefix);
		return n == null ? 1 : n;
	}
}
