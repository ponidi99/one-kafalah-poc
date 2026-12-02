package id.co.pgi.onekafalah.sertifikatijk.infra.persistence;

import id.co.pgi.onekafalah.sertifikatijk.infra.kafka.ProcessedEvent;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProcessedEventRepository extends JpaRepository<ProcessedEvent, UUID> {
}
