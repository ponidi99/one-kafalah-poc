package id.co.pgi.onekafalah.originasi.infra.persistence;

import id.co.pgi.onekafalah.originasi.domain.persetujuan.Persetujuan;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PersetujuanRepository extends JpaRepository<Persetujuan, Long> {

	List<Persetujuan> findByPermohonanIdOrderByIdAsc(Long permohonanId);
}
