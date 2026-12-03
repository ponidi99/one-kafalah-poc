package id.co.pgi.onekafalah.originasi.app;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

class ResetDemoServiceTest {

	private static final Pattern CREATE = Pattern.compile("(?i)CREATE TABLE\\s+(?:IF NOT EXISTS\\s+)?(\\w+)");

	/** Penjaga: tabel baru dari migrasi V3+ harus ikut di-reset (atau sengaja dikecualikan di sini). */
	@Test
	void semuaTabelMigrasiIkutDiReset() throws IOException {
		Set<String> tabel = new TreeSet<>();
		for (Resource r : new PathMatchingResourcePatternResolver().getResources("classpath:db/migration/V*.sql")) {
			Matcher m = CREATE.matcher(r.getContentAsString(StandardCharsets.UTF_8));
			while (m.find()) {
				tabel.add(m.group(1).toLowerCase());
			}
		}
		assertThat(tabel).isNotEmpty();
		assertThat(new TreeSet<>(ResetDemoService.TABEL)).isEqualTo(tabel);
	}
}
