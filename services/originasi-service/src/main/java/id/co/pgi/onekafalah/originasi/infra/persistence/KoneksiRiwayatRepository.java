package id.co.pgi.onekafalah.originasi.infra.persistence;

import id.co.pgi.onekafalah.originasi.domain.koneksi.KoneksiRiwayat;
import org.springframework.data.jpa.repository.JpaRepository;

public interface KoneksiRiwayatRepository extends JpaRepository<KoneksiRiwayat, Long> {
}
