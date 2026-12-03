package id.co.pgi.onekafalah.originasi.infra.persistence;

import id.co.pgi.onekafalah.originasi.domain.integrasi.IntegrationLog;
import java.util.List;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface IntegrationLogRepository extends JpaRepository<IntegrationLog, Long>, JpaSpecificationExecutor<IntegrationLog> {

	List<IntegrationLog> findByOrderByIdDesc(Limit limit);

	List<IntegrationLog> findByKodeKoneksiOrderByIdDesc(String kodeKoneksi, Limit limit);
}
