package id.co.pgi.onekafalah.originasi.infra.persistence;

import id.co.pgi.onekafalah.originasi.domain.permohonan.BlacklistShs;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BlacklistShsRepository extends JpaRepository<BlacklistShs, String> {
}
