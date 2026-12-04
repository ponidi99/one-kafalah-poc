package id.co.pgi.onekafalah.klaim.infra.rules;

import id.co.pgi.onekafalah.klaim.domain.klaim.KeputusanKlaim;
import id.co.pgi.onekafalah.klaim.domain.klaim.KlaimFakta;
import id.co.pgi.onekafalah.klaim.domain.klaim.KlaimParams;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.List;
import org.kie.api.KieBase;
import org.kie.api.KieServices;
import org.kie.api.builder.Message;
import org.kie.api.builder.Results;
import org.kie.api.io.ResourceType;
import org.kie.internal.utils.KieHelper;
import org.springframework.stereotype.Component;

/**
 * Drools {@code rules/klaim.drl} (docs/01 §5.4). KieBase dibangun sekali (singleton); setiap evaluasi memakai
 * stateless session baru.
 */
@Component
public class KlaimRulesEngine {

	static final String DRL = "rules/klaim.drl";

	private final KieBase kieBase;

	public KlaimRulesEngine() {
		KieHelper helper = new KieHelper();
		try (InputStream in = KlaimRulesEngine.class.getClassLoader().getResourceAsStream(DRL)) {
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

	public KeputusanKlaim evaluasi(KlaimFakta fakta, KlaimParams params) {
		KeputusanKlaim keputusan = new KeputusanKlaim();
		kieBase.newStatelessKieSession().execute(List.of(fakta, params, keputusan));
		return keputusan;
	}
}
