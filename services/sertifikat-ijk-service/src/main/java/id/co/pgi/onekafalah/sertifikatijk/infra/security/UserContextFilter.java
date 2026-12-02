package id.co.pgi.onekafalah.sertifikatijk.infra.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/** Membaca {@code X-User} dan {@code X-Roles} ke {@link UserContext} selama request berjalan. */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class UserContextFilter extends OncePerRequestFilter {

	public static final String USER_HEADER = "X-User";
	public static final String ROLES_HEADER = "X-Roles";

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		UserContext.set(CurrentUser.fromHeaders(request.getHeader(USER_HEADER), request.getHeader(ROLES_HEADER)));
		try {
			chain.doFilter(request, response);
		}
		finally {
			UserContext.clear();
		}
	}
}
