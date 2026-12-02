package id.co.pgi.onekafalah.sertifikatijk.api;

import id.co.pgi.onekafalah.sertifikatijk.api.dto.HitungIjkRequest;
import id.co.pgi.onekafalah.sertifikatijk.domain.ijk.IjkCalculator;
import id.co.pgi.onekafalah.sertifikatijk.domain.ijk.IjkInput;
import id.co.pgi.onekafalah.sertifikatijk.domain.ijk.IjkResult;
import id.co.pgi.onekafalah.sertifikatijk.domain.ijk.MetodeIjk;
import id.co.pgi.onekafalah.sertifikatijk.domain.ijk.SkemaAngsuran;
import jakarta.validation.Valid;
import java.math.BigDecimal;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** Engine IJK stateless (docs/01 §5.2, docs/02 §2). */
@RestController
@RequestMapping("/api/ijk")
public class IjkController {

	private final IjkCalculator calculator = new IjkCalculator();

	@PostMapping("/hitung")
	public IjkResult hitung(@Valid @RequestBody HitungIjkRequest req) {
		HitungIjkRequest.Params p = req.params();
		if (p.metodeIjk() == MetodeIjk.OUTSTANDING && p.skemaAngsuran() == null) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
					"params.skemaAngsuran wajib diisi untuk metode OUTSTANDING");
		}
		if (p.metodeIjk() == MetodeIjk.OUTSTANDING && p.skemaAngsuran() == SkemaAngsuran.ANUITAS
				&& req.marginPerTahun() == null) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
					"marginPerTahun wajib diisi untuk skema ANUITAS");
		}
		return calculator.hitung(new IjkInput(req.plafond(), req.tenorBulan(), req.marginPerTahun(), p.coverage(),
				p.metodeIjk(), p.skemaAngsuran(), p.tarifIjkPerTahun(), nol(p.biayaMeterai()),
				nol(p.biayaAdministrasi())));
	}

	private static BigDecimal nol(BigDecimal v) {
		return v == null ? BigDecimal.ZERO : v;
	}
}
