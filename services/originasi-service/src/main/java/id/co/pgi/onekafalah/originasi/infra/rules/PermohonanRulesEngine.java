package id.co.pgi.onekafalah.originasi.infra.rules;

import id.co.pgi.onekafalah.originasi.domain.permohonan.BlacklistHit;
import id.co.pgi.onekafalah.originasi.domain.permohonan.KeputusanRules;
import id.co.pgi.onekafalah.originasi.domain.permohonan.PermohonanFakta;
import id.co.pgi.onekafalah.originasi.domain.permohonan.SisaUcl;
import id.co.pgi.onekafalah.originasi.domain.pks.PksParams;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import org.kie.api.KieBase;
import org.kie.api.io.ResourceType;
import org.kie.api.runtime.StatelessKieSession;
import org.kie.internal.utils.KieHelper;
import org.kie.api.builder.Message;
import org.kie.api.builder.Results;
import org.kie.api.KieServices;
import org.springframework.stereotype.Component;

/**
 * Drools {@code rules/permohonan.drl} (docs/01 §5.3). KieBase dibangun sekali (singleton, saat bean dibuat); setiap
 * evaluasi memakai stateless session baru.
 */
@Component
public class PermohonanRulesEngine {

	static final String DRL = "rules/permohonan.drl";

	private final KieBase kieBase;

	public PermohonanRulesEngine() {
		KieHelper helper = new KieHelper();
		try (InputStream in = PermohonanRulesEngine.class.getClassLoader().getResourceAsStream(DRL)) {
			if (in == null) {
				throw new IllegalStateException(DRL + " tidak ditemukan di classpath");
			}
			helper.addResource(KieServices.get().getResources().newByteArrayResource(in.readAllBytes())
				.setSourcePath("src/main/resources/" + DRL), ResourceType.DRL);
		}
		catch (IOException ex) {
			throw new UncheckedIOException(ex);
		}
		Results results = helper.verify();
		if (results.hasMessages(Message.Level.ERROR)) {
			throw new IllegalStateException("DRL tidak valid: " + results.getMessages(Message.Level.ERROR));
		}
		this.kieBase = helper.build();
	}

	public KeputusanRules evaluasi(PermohonanFakta permohonan, PksParams params, SisaUcl sisaUcl,
			BlacklistHit blacklistHit) {
		KeputusanRules keputusan = new KeputusanRules();
		List<Object> fakta = new ArrayList<>(List.of(permohonan, params, sisaUcl, keputusan));
		if (blacklistHit != null) {
			fakta.add(blacklistHit);
		}
		StatelessKieSession session = kieBase.newStatelessKieSession();
		session.execute(fakta);
		return keputusan;
	}
}
