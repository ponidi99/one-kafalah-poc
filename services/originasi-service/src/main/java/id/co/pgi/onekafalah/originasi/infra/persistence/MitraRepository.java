package id.co.pgi.onekafalah.originasi.infra.persistence;

import id.co.pgi.onekafalah.originasi.domain.pks.Mitra;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MitraRepository extends JpaRepository<Mitra, Long> {

	Optional<Mitra> findByApiKeyAndAktifTrue(String apiKey);
}
