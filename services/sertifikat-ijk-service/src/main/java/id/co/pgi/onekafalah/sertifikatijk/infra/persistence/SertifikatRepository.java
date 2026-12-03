package id.co.pgi.onekafalah.sertifikatijk.infra.persistence;

import id.co.pgi.onekafalah.sertifikatijk.domain.sertifikat.Sertifikat;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SertifikatRepository extends JpaRepository<Sertifikat, Long> {

	Optional<Sertifikat> findByNomor(String nomor);

	Optional<Sertifikat> findByTagihanId(Long tagihanId);

	List<Sertifikat> findAllByOrderByIdDesc();

	List<Sertifikat> findByNikOrderByIdDesc(String nik);
}
