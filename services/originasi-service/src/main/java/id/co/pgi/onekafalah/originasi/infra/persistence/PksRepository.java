package id.co.pgi.onekafalah.originasi.infra.persistence;

import id.co.pgi.onekafalah.originasi.domain.pks.Pks;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface PksRepository extends JpaRepository<Pks, Long> {

	@Query("select p from Pks p join fetch p.mitra join fetch p.produk order by p.id")
	List<Pks> findAllWithMitraProduk();

	@Query("select p from Pks p join fetch p.mitra join fetch p.produk where p.id = :id")
	Optional<Pks> findWithMitraProduk(Long id);
}
