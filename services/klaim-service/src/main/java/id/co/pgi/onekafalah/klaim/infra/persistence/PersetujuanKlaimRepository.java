package id.co.pgi.onekafalah.klaim.infra.persistence;

import id.co.pgi.onekafalah.klaim.domain.persetujuan.PersetujuanKlaim;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PersetujuanKlaimRepository extends JpaRepository<PersetujuanKlaim, Long> {

	List<PersetujuanKlaim> findByKlaimIdOrderByLevelAscIdAsc(Long klaimId);
}
