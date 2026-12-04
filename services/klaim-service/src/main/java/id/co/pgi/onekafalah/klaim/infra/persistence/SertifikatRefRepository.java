package id.co.pgi.onekafalah.klaim.infra.persistence;

import id.co.pgi.onekafalah.klaim.domain.sertifikat.SertifikatRef;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SertifikatRefRepository extends JpaRepository<SertifikatRef, String> {

	List<SertifikatRef> findAllByOrderByDiperbaruiPadaDesc();

	List<SertifikatRef> findByNikOrderByDiperbaruiPadaDesc(String nik);
}
