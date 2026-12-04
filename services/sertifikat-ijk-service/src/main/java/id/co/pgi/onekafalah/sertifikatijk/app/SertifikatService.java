package id.co.pgi.onekafalah.sertifikatijk.app;

import id.co.pgi.onekafalah.sertifikatijk.domain.sertifikat.Sertifikat;
import id.co.pgi.onekafalah.sertifikatijk.infra.pdf.SertifikatPdfRenderer;
import id.co.pgi.onekafalah.sertifikatijk.infra.persistence.SertifikatRepository;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/**
 * Baca Sertifikat Kafalah + PDF. Nomor sertifikat berisi '/', jadi dicari lewat query {@code ?nomor=} atau id numerik
 * – tidak pernah sebagai segmen path (Tomcat menolak %2F, nginx men-decode-nya). PDF dirender saat diminta, di luar
 * transaksi DB.
 */
@Service
public class SertifikatService {

	private final SertifikatRepository repository;
	private final SertifikatPdfRenderer renderer;

	public SertifikatService(SertifikatRepository repository, SertifikatPdfRenderer renderer) {
		this.repository = repository;
		this.renderer = renderer;
	}

	public record PdfSertifikat(String nomor, byte[] isi) {

		/** Nama file aman untuk header Content-Disposition, mis. {@code Sertifikat-SK-JKT-202612-000001.pdf}. */
		public String namaFile() {
			return "Sertifikat-" + nomor.replaceAll("[^A-Za-z0-9]+", "-") + ".pdf";
		}
	}

	public List<Sertifikat> daftar(String nik) {
		return nik == null || nik.isBlank() ? repository.findAllByOrderByIdDesc()
				: repository.findByNikOrderByIdDesc(nik.trim());
	}

	public Sertifikat detail(Long id) {
		return repository.findById(id)
			.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Sertifikat id " + id + " tidak ditemukan."));
	}

	public Sertifikat detail(String nomor) {
		if (nomor == null || nomor.isBlank()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Parameter nomor wajib diisi.");
		}
		return repository.findByNomor(nomor.trim())
			.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Sertifikat " + nomor + " tidak ditemukan."));
	}

	public PdfSertifikat pdf(Sertifikat s) {
		return new PdfSertifikat(s.getNomor(), renderer.render(s));
	}
}
