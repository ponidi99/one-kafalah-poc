package id.co.pgi.onekafalah.sertifikatijk.infra.persistence;

import id.co.pgi.onekafalah.sertifikatijk.domain.tagihan.StatusTagihan;
import id.co.pgi.onekafalah.sertifikatijk.domain.tagihan.TagihanIjk;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface TagihanIjkRepository extends JpaRepository<TagihanIjk, Long> {

	boolean existsByPermohonanId(Long permohonanId);

	List<TagihanIjk> findAllByOrderByIdDesc();

	List<TagihanIjk> findByStatusOrderByIdDesc(StatusTagihan status);

	/** SELECT … FOR UPDATE: dua klik bayar bersamaan tidak bisa sama-sama melunasi. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select t from TagihanIjk t where t.id = :id")
	Optional<TagihanIjk> cariUntukUbah(Long id);
}
