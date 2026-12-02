package id.co.pgi.onekafalah.sertifikatijk.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Properties;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.core.io.ClassPathResource;

/**
 * Menjaga application.yml sesuai CLAUDE.md ("Runtime: OpenShift" dan "Resource budget") tanpa menyalakan Spring
 * context: YAML dibaca sebagai properties apa adanya (placeholder tidak di-resolve).
 */
class ApplicationConfigTest {

	private static Properties props;

	@BeforeAll
	static void load() {
		var yaml = new YamlPropertiesFactoryBean();
		yaml.setResources(new ClassPathResource("application.yml"));
		props = yaml.getObject();
	}

	@Test
	void konfigurasiDariEnvVarDenganDefaultLocalhost() {
		assertThat(props.getProperty("server.port")).isEqualTo("${SERVER_PORT:8082}");
		assertThat(props.getProperty("spring.datasource.url"))
			.isEqualTo("jdbc:postgresql://${DB_HOST:localhost}:5432/${DB_NAME:sertifikat_ijk}");
		assertThat(props.getProperty("spring.datasource.username")).startsWith("${DB_USER:");
		assertThat(props.getProperty("spring.datasource.password")).startsWith("${DB_PASSWORD:");
		assertThat(props.getProperty("spring.kafka.bootstrap-servers")).isEqualTo("${KAFKA_BOOTSTRAP:localhost:29092}");
	}

	@Test
	void resourceBudget() {
		assertThat(props.getProperty("spring.datasource.hikari.maximum-pool-size")).isEqualTo("5");
		assertThat(props.getProperty("spring.datasource.hikari.minimum-idle")).isEqualTo("1");
		assertThat(props.getProperty("spring.jpa.open-in-view")).isEqualTo("false");
		assertThat(props.getProperty("server.tomcat.threads.max")).isEqualTo("40");
		assertThat(props.getProperty("spring.kafka.listener.concurrency")).isEqualTo("1");
	}

	@Test
	void probeDanGracefulShutdown() {
		assertThat(props.getProperty("management.endpoint.health.probes.enabled")).isEqualTo("true");
		assertThat(props.getProperty("server.shutdown")).isEqualTo("graceful");
	}

	@Test
	void topicFahDefaultDanCoaDocs02() {
		assertThat(props.getProperty("onekafalah.fah.topic-default")).isEqualTo("fah.jurnal.v1");
		assertThat(props.getProperty("onekafalah.coa.piutang-ijk.debit.kode")).isEqualTo("1.1.3.01");
		assertThat(props.getProperty("onekafalah.coa.piutang-ijk.kredit.kode")).isEqualTo("2.1.5.01");
		assertThat(props.getProperty("onekafalah.coa.penerimaan-ijk.debit.kode")).isEqualTo("1.1.1.02");
		assertThat(props.getProperty("onekafalah.coa.penerimaan-ijk.kredit.kode")).isEqualTo("1.1.3.01");
	}
}
