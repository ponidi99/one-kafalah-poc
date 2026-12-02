package id.co.pgi.onekafalah.sertifikatijk.infra.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class CorrelationIdFilterTest {

	private final CorrelationIdFilter filter = new CorrelationIdFilter();

	@Test
	void memakaiCorrelationIdDariKlien() throws Exception {
		var request = new MockHttpServletRequest("GET", "/api/x");
		request.addHeader(CorrelationIdFilter.HEADER, "abc-123");
		var response = new MockHttpServletResponse();
		var seenInChain = new AtomicReference<String>();

		filter.doFilter(request, response, new MockFilterChain() {
			@Override
			public void doFilter(jakarta.servlet.ServletRequest req, jakarta.servlet.ServletResponse res) {
				seenInChain.set(CorrelationIdFilter.current());
			}
		});

		assertThat(seenInChain.get()).isEqualTo("abc-123");
		assertThat(response.getHeader(CorrelationIdFilter.HEADER)).isEqualTo("abc-123");
		assertThat(MDC.get(CorrelationIdFilter.MDC_KEY)).as("MDC dibersihkan setelah request").isNull();
	}

	@Test
	void membuatUuidBilaTidakAda() throws Exception {
		var response = new MockHttpServletResponse();
		filter.doFilter(new MockHttpServletRequest("GET", "/api/x"), response, new MockFilterChain());

		assertThat(response.getHeader(CorrelationIdFilter.HEADER))
			.matches("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");
	}

	@Test
	void menggantiNilaiTidakAman() throws Exception {
		var request = new MockHttpServletRequest("GET", "/api/x");
		request.addHeader(CorrelationIdFilter.HEADER, "bad\r\nInjected: header");
		var response = new MockHttpServletResponse();
		filter.doFilter(request, response, new MockFilterChain());

		assertThat(response.getHeader(CorrelationIdFilter.HEADER)).doesNotContain("Injected").hasSize(36);
	}
}
