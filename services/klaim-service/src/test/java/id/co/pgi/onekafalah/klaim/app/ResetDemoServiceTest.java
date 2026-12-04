package id.co.pgi.onekafalah.klaim.app;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

class ResetDemoServiceTest {

	@Test
	void semuaTabelV1DiTruncate() throws IOException {
		String v1 = new ClassPathResource("db/migration/V1__schema.sql").getContentAsString(StandardCharsets.UTF_8);
		var m = Pattern.compile("CREATE TABLE (\\w+)").matcher(v1);
		java.util.List<String> tabel = new java.util.ArrayList<>();
		while (m.find()) {
			tabel.add(m.group(1));
		}
		assertThat(ResetDemoService.TABEL).containsExactlyInAnyOrderElementsOf(tabel);
	}
}
