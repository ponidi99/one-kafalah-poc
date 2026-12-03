package id.co.pgi.onekafalah.originasi.api;

import id.co.pgi.onekafalah.originasi.infra.ods.OdsReader;
import jakarta.validation.constraints.Pattern;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Data nasabah existing dari koneksi ODS_SOURCE aktif (docs/02 §1, §5). Tanpa nik → semua baris. */
@RestController
@Validated
public class OdsController {

	private final OdsReader reader;

	public OdsController(OdsReader reader) {
		this.reader = reader;
	}

	@GetMapping("/api/ods/nasabah")
	public OdsReader.Hasil nasabah(@RequestParam(required = false) @Pattern(regexp = "\\d{16}") String nik) {
		return reader.cari(nik);
	}
}
