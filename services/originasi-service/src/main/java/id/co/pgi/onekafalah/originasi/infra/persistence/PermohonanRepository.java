package id.co.pgi.onekafalah.originasi.infra.persistence;

import id.co.pgi.onekafalah.originasi.domain.permohonan.Permohonan;
import id.co.pgi.onekafalah.originasi.domain.permohonan.StatusPermohonan;
import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface PermohonanRepository extends JpaRepository<Permohonan, Long> {

	List<Permohonan> findAllByOrderByIdDesc();

	List<Permohonan> findByStatusOrderByIdDesc(StatusPermohonan status);

	/** Pemakaian UCL: total nilai penjaminan permohonan PKS yang masih/sudah dijamin. */
	@Query("select coalesce(sum(p.nilaiPenjaminan), 0) from Permohonan p where p.pksId = :pksId and p.status in :status")
	BigDecimal totalNilaiPenjaminan(Long pksId, Collection<StatusPermohonan> status);
}
