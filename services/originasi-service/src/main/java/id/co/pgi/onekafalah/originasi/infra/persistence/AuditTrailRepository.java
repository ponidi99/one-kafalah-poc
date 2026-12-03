package id.co.pgi.onekafalah.originasi.infra.persistence;

import id.co.pgi.onekafalah.originasi.domain.audit.AuditTrail;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface AuditTrailRepository extends JpaRepository<AuditTrail, Long>, JpaSpecificationExecutor<AuditTrail> {
}
