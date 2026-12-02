package id.co.pgi.onekafalah.originasi;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class OriginasiServiceApplication {

	public static void main(String[] args) {
		SpringApplication.run(OriginasiServiceApplication.class, args);
	}
}
