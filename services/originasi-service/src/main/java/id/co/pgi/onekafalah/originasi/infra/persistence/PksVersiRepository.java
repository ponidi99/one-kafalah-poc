package id.co.pgi.onekafalah.originasi.infra.persistence;

import id.co.pgi.onekafalah.originasi.domain.pks.PksVersi;
import id.co.pgi.onekafalah.originasi.domain.pks.StatusVersi;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface PksVersiRepository extends JpaRepository<PksVersi, Long> {

	Optional<PksVersi> findByPksIdAndStatus(Long pksId, StatusVersi status);

	List<PksVersi> findByStatus(StatusVersi status);

	List<PksVersi> findByPksIdOrderByVersiDesc(Long pksId);

	@Query("select coalesce(max(v.versi), 0) from PksVersi v where v.pksId = :pksId")
	int maxVersi(Long pksId);

	/** Dijalankan langsung (bukan saat flush) agar index unik versi AKTIF tidak bentrok saat insert versi baru. */
	@Modifying(flushAutomatically = true)
	@Query("update PksVersi v set v.status = id.co.pgi.onekafalah.originasi.domain.pks.StatusVersi.NONAKTIF "
			+ "where v.pksId = :pksId and v.status = id.co.pgi.onekafalah.originasi.domain.pks.StatusVersi.AKTIF")
	int nonaktifkan(Long pksId);
}
