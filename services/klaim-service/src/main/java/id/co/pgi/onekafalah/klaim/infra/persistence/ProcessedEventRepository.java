package id.co.pgi.onekafalah.klaim.infra.persistence;

import id.co.pgi.onekafalah.klaim.infra.kafka.ProcessedEvent;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProcessedEventRepository extends JpaRepository<ProcessedEvent, UUID> {
}
