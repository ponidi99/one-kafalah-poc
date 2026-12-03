package id.co.pgi.onekafalah.originasi.api;

import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import id.co.pgi.onekafalah.originasi.app.AuditQueryService;
import id.co.pgi.onekafalah.originasi.app.IntegrationLogService;
import id.co.pgi.onekafalah.originasi.app.ResetDemoService;
import id.co.pgi.onekafalah.originasi.infra.ifgid.IfgIdClient;
import id.co.pgi.onekafalah.originasi.infra.security.UserContextFilter;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class AuditAdminControllerTest {

	private final AuditQueryService audit = mock();
	private final IntegrationLogService log = mock();
	private final ResetDemoService reset = mock();
	private final MockMvc mvc = MockMvcBuilders
		.standaloneSetup(new AuditController(audit), new IntegrasiController(log, mock(IfgIdClient.class)),
				new AdminController(reset))
		.addFilters(new UserContextFilter())
		.setControllerAdvice(new ProblemDetailsHandler())
		.build();

	@Test
	void auditMemakaiFilterPagingDanHeaderTotal() throws Exception {
		var baris = new AuditQueryService.AuditView(9L, "KONEKSI", "IFG_ID", "APPROVE", "approver.konfig", null, null,
				"c1", null);
		when(audit.cari(new AuditQueryService.Filter("KONEKSI", "IFG_ID", null, null), 1, 20))
			.thenReturn(new PageImpl<>(List.of(baris), PageRequest.of(1, 20), 21));
		mvc.perform(get("/api/audit?entitas=KONEKSI&entitasId=IFG_ID&page=1&size=20"))
			.andExpect(status().isOk())
			.andExpect(header().string("X-Total-Count", "21"))
			.andExpect(jsonPath("$[0].user").value("approver.konfig"))
			.andExpect(jsonPath("$[0].aksi").value("APPROVE"));
	}

	@Test
	void integrationLogTetapArrayDenganFilterSukses() throws Exception {
		when(log.cari(eq("IFG_ID"), eq(false), isNull(), eq(0), eq(50)))
			.thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 50), 0));
		mvc.perform(get("/api/integration-log?kode=IFG_ID&sukses=false"))
			.andExpect(status().isOk())
			.andExpect(header().string("X-Total-Count", "0"))
			.andExpect(jsonPath("$").isArray());
		verify(log).cari("IFG_ID", false, null, 0, 50);
	}

	@Test
	void resetDemoButuhRoleAdminKonfigurasi() throws Exception {
		mvc.perform(post("/api/admin/reset-demo").header("X-User", "maker.jkt").header("X-Roles", "MAKER_CABANG"))
			.andExpect(status().isForbidden());
		verifyNoInteractions(reset);
		when(reset.reset()).thenReturn(new ResetDemoService.Hasil(3, 1, List.of("PKS:1")));
		mvc.perform(post("/api/admin/reset-demo").header("X-User", "admin.konfig")
			.header("X-Roles", "ADMIN_KONFIGURASI"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.permohonanDihapus").value(3));
	}
}
