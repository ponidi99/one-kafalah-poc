package id.co.pgi.onekafalah.originasi.app;

import id.co.pgi.onekafalah.originasi.domain.audit.AuditTrail;
import id.co.pgi.onekafalah.originasi.infra.persistence.AuditTrailRepository;
import id.co.pgi.onekafalah.originasi.infra.security.UserContext;
import id.co.pgi.onekafalah.originasi.infra.web.CorrelationIdFilter;
import java.time.Clock;
import java.time.OffsetDateTime;
import org.springframework.stereotype.Service;

/** Menulis audit_trail (sebelum/sesudah JSON, pengguna, correlation id) di transaksi pemanggil. */
@Service
public class AuditService {

	private final AuditTrailRepository repository;
	private final Clock clock;

	public AuditService(AuditTrailRepository repository, Clock clock) {
		this.repository = repository;
		this.clock = clock;
	}

	public AuditTrail catat(String entitas, String entitasId, String aksi, String sebelumJson, String sesudahJson) {
		return repository.save(new AuditTrail(entitas, entitasId, aksi, sebelumJson, sesudahJson,
				UserContext.get().username(), CorrelationIdFilter.current(), OffsetDateTime.now(clock)));
	}
}
