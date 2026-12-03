package id.co.pgi.onekafalah.originasi.app;

import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.data.jpa.domain.Specification;

/** Filter kesamaan opsional (nilai null/kosong diabaikan) untuk layar audit dan integration log. */
final class Saring {

	private Saring() {
	}

	static <T> Specification<T> sama(Map<String, Object> filter) {
		return (root, query, cb) -> {
			List<Predicate> p = new ArrayList<>();
			filter.forEach((field, nilai) -> {
				if (nilai != null && !(nilai instanceof String s && s.isBlank())) {
					p.add(cb.equal(root.get(field), nilai instanceof String s ? s.strip() : nilai));
				}
			});
			return cb.and(p.toArray(Predicate[]::new));
		};
	}
}
