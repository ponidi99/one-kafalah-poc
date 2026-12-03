package id.co.pgi.onekafalah.klaim.infra;

import java.time.Clock;
import java.time.ZoneId;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Satu sumber waktu (WIB): tanggal pengajuan klaim (K05), timestamp event; unit test memakai Clock tetap. */
@Configuration(proxyBeanMethods = false)
public class WaktuConfig {

	public static final ZoneId WIB = ZoneId.of("Asia/Jakarta");

	@Bean
	Clock clock() {
		return Clock.system(WIB);
	}
}
