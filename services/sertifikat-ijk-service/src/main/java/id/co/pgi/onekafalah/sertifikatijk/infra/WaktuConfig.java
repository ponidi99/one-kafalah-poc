package id.co.pgi.onekafalah.sertifikatijk.infra;

import java.time.Clock;
import java.time.ZoneId;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Satu sumber waktu (WIB) agar timestamp event memakai offset +07:00 dan unit test bisa memakai Clock tetap. */
@Configuration(proxyBeanMethods = false)
public class WaktuConfig {

	public static final ZoneId WIB = ZoneId.of("Asia/Jakarta");

	@Bean
	Clock clock() {
		return Clock.system(WIB);
	}
}
