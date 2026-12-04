package id.co.pgi.onekafalah.klaim.infra.persistence;

import id.co.pgi.onekafalah.klaim.domain.klaim.Klaim;
import id.co.pgi.onekafalah.klaim.domain.klaim.StatusKlaim;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface KlaimRepository extends JpaRepository<Klaim, Long> {

	List<Klaim> findAllByOrderByIdDesc();

	boolean existsByNomorSertifikatAndStatus(String nomorSertifikat, StatusKlaim status);
}
