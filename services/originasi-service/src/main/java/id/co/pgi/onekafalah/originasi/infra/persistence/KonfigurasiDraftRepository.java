package id.co.pgi.onekafalah.originasi.infra.persistence;

import id.co.pgi.onekafalah.originasi.domain.konfigurasi.KonfigurasiDraft;
import id.co.pgi.onekafalah.originasi.domain.konfigurasi.StatusDraft;
import id.co.pgi.onekafalah.originasi.domain.konfigurasi.TipeKonfigurasi;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface KonfigurasiDraftRepository extends JpaRepository<KonfigurasiDraft, Long> {

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select d from KonfigurasiDraft d where d.id = :id")
	Optional<KonfigurasiDraft> findForUpdate(Long id);

	@Query("select d from KonfigurasiDraft d where (:status is null or d.status = :status) "
			+ "and (:tipe is null or d.tipe = :tipe) order by d.dibuatPada desc")
	List<KonfigurasiDraft> cari(StatusDraft status, TipeKonfigurasi tipe);

	List<KonfigurasiDraft> findByTipeAndReferensiOrderByDibuatPadaDesc(TipeKonfigurasi tipe, String referensi);
}
