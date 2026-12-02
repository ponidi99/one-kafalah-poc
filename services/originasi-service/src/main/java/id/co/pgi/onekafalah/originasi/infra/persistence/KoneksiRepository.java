package id.co.pgi.onekafalah.originasi.infra.persistence;

import id.co.pgi.onekafalah.originasi.domain.koneksi.Koneksi;
import org.springframework.data.jpa.repository.JpaRepository;

public interface KoneksiRepository extends JpaRepository<Koneksi, String> {
}
