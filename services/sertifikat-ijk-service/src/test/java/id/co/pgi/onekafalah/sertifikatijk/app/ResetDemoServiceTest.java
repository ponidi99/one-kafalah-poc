package id.co.pgi.onekafalah.sertifikatijk.app;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

class ResetDemoServiceTest {

	private static String baca(String path) throws IOException {
		return new ClassPathResource(path).getContentAsString(StandardCharsets.UTF_8);
	}

	@Test
	void semuaTabelV1DiTruncate() throws IOException {
		var m = Pattern.compile("CREATE TABLE (\\w+)").matcher(baca("db/migration/V1__schema.sql"));
		List<String> tabel = new ArrayList<>();
		while (m.find()) {
			tabel.add(m.group(1));
		}
		assertThat(ResetDemoService.TABEL).containsExactlyInAnyOrderElementsOf(tabel);
	}

	@Test
	void dataSeedV3SamaDenganMigrasi() throws IOException {
		String v3 = baca("db/migration/V3__sertifikat_mitra.sql").replaceAll("\\s+", " ");
		assertThat(v3).contains(ResetDemoService.SEED_V3.replaceAll("\\s+", " "));
	}
}
