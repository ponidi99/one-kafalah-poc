package id.co.pgi.onekafalah.klaim.infra.persistence;

import id.co.pgi.onekafalah.klaim.infra.outbox.OutboxEvent;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface OutboxEventRepository extends JpaRepository<OutboxEvent, UUID> {

	/** Batch berikutnya; SKIP LOCKED agar aman bila suatu saat ada lebih dari satu replika. */
	@Query(value = "select * from outbox_event where status = 'BARU' order by dibuat_pada limit :batas "
			+ "for update skip locked", nativeQuery = true)
	List<OutboxEvent> ambilBatchBaru(int batas);

	List<OutboxEvent> findTop100ByStatusOrderByDibuatPadaDesc(String status);
}
