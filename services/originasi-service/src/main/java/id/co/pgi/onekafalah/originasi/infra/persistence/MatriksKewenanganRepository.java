package id.co.pgi.onekafalah.originasi.infra.persistence;

import id.co.pgi.onekafalah.originasi.domain.matriks.MatriksKewenangan;
import id.co.pgi.onekafalah.originasi.domain.pks.StatusVersi;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface MatriksKewenanganRepository extends JpaRepository<MatriksKewenangan, Long> {

	List<MatriksKewenangan> findByProsesAndStatusOrderByLevel(String proses, StatusVersi status);

	@Query("select coalesce(max(m.versi), 0) from MatriksKewenangan m where m.proses = :proses")
	int maxVersi(String proses);

	@Modifying(flushAutomatically = true)
	@Query("update MatriksKewenangan m set m.status = id.co.pgi.onekafalah.originasi.domain.pks.StatusVersi.NONAKTIF "
			+ "where m.proses = :proses and m.status = id.co.pgi.onekafalah.originasi.domain.pks.StatusVersi.AKTIF")
	int nonaktifkan(String proses);
}
