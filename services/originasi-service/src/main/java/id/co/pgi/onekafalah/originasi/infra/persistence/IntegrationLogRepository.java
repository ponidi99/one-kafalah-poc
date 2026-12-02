package id.co.pgi.onekafalah.originasi.infra.persistence;

import id.co.pgi.onekafalah.originasi.domain.integrasi.IntegrationLog;
import java.util.List;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IntegrationLogRepository extends JpaRepository<IntegrationLog, Long> {

	List<IntegrationLog> findByOrderByIdDesc(Limit limit);

	List<IntegrationLog> findByKodeKoneksiOrderByIdDesc(String kodeKoneksi, Limit limit);
}
