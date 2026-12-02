package id.co.pgi.onekafalah.sertifikatijk.infra.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import java.util.regex.Pattern;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Setiap request membawa {@code X-Correlation-Id}: dipakai bila dikirim klien, dibuat (UUID) bila tidak ada.
 * Nilainya masuk MDC {@code correlationId} (pola log), header response, dan atribut request.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CorrelationIdFilter extends OncePerRequestFilter {

	public static final String HEADER = "X-Correlation-Id";
	public static final String MDC_KEY = "correlationId";

	/** Hanya karakter aman untuk log/header; nilai lain diganti UUID baru. */
	private static final Pattern SAFE = Pattern.compile("[A-Za-z0-9._:-]{1,64}");

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		String incoming = request.getHeader(HEADER);
		String correlationId = incoming != null && SAFE.matcher(incoming).matches()
				? incoming
				: UUID.randomUUID().toString();
		MDC.put(MDC_KEY, correlationId);
		request.setAttribute(MDC_KEY, correlationId);
		response.setHeader(HEADER, correlationId);
		try {
			chain.doFilter(request, response);
		}
		finally {
			MDC.remove(MDC_KEY);
		}
	}

	/** Correlation id request yang sedang berjalan, atau {@code null} di luar request. */
	public static String current() {
		return MDC.get(MDC_KEY);
	}
}
