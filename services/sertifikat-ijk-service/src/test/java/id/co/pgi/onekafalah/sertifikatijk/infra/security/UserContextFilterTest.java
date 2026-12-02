package id.co.pgi.onekafalah.sertifikatijk.infra.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class UserContextFilterTest {

	private final UserContextFilter filter = new UserContextFilter();

	@Test
	void mengisiUserDanRoleSelamaRequest() throws Exception {
		var request = new MockHttpServletRequest("GET", "/api/x");
		request.addHeader(UserContextFilter.USER_HEADER, "budi");
		request.addHeader(UserContextFilter.ROLES_HEADER, " maker , kepala_cabang,,");
		var seen = new AtomicReference<CurrentUser>();

		filter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain() {
			@Override
			public void doFilter(jakarta.servlet.ServletRequest req, jakarta.servlet.ServletResponse res) {
				seen.set(UserContext.get());
			}
		});

		assertThat(seen.get().username()).isEqualTo("budi");
		assertThat(seen.get().roles()).containsExactly("MAKER", "KEPALA_CABANG");
		assertThat(seen.get().hasRole("kepala_cabang")).isTrue();
		assertThat(seen.get().hasAnyRole("CHECKER", "MAKER")).isTrue();
		assertThat(UserContext.get().isAnonymous()).as("dibersihkan setelah request").isTrue();
	}

	@Test
	void tanpaHeaderMenjadiAnonymous() {
		CurrentUser user = CurrentUser.fromHeaders(null, null);
		assertThat(user.isAnonymous()).isTrue();
		assertThat(user.roles()).isEmpty();
		assertThat(CurrentUser.fromHeaders("  ", "").isAnonymous()).isTrue();
	}
}
