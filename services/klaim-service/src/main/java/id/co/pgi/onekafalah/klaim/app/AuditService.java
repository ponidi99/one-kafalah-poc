package id.co.pgi.onekafalah.klaim.app;

import id.co.pgi.onekafalah.klaim.infra.security.UserContext;
import id.co.pgi.onekafalah.klaim.infra.web.CorrelationIdFilter;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/** Audit trail (CLAUDE.md: setiap keputusan menulis before/after JSON, user, waktu) di transaksi pemanggil. */
@Service
public class AuditService {

	private final JdbcTemplate jdbc;
	private final JsonMapper mapper;

	public AuditService(JdbcTemplate jdbc, JsonMapper mapper) {
		this.jdbc = jdbc;
		this.mapper = mapper;
	}

	@Transactional(propagation = Propagation.MANDATORY)
	public void catat(String entitas, String entitasId, String aksi, Object sebelum, Object sesudah) {
		jdbc.update("insert into audit_trail (entitas, entitas_id, aksi, sebelum, sesudah, pengguna, correlation_id) "
				+ "values (?, ?, ?, ?::jsonb, ?::jsonb, ?, ?)", entitas, entitasId, aksi, json(sebelum), json(sesudah),
				UserContext.get().username(), CorrelationIdFilter.current());
	}

	private String json(Object o) {
		return o == null ? null : mapper.writeValueAsString(o);
	}
}
