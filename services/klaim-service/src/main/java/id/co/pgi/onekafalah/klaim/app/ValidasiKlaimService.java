package id.co.pgi.onekafalah.klaim.app;

import id.co.pgi.onekafalah.klaim.api.dto.KlaimRequest;
import id.co.pgi.onekafalah.klaim.domain.klaim.KeputusanKlaim;
import id.co.pgi.onekafalah.klaim.domain.klaim.KlaimFakta;
import id.co.pgi.onekafalah.klaim.domain.klaim.KlaimParams;
import id.co.pgi.onekafalah.klaim.domain.sertifikat.SertifikatRef;
import id.co.pgi.onekafalah.klaim.infra.persistence.SertifikatRefRepository;
import id.co.pgi.onekafalah.klaim.infra.rules.KlaimRulesEngine;
import java.time.Clock;
import java.time.LocalDate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Validasi klaim K01–K06 (docs/01 §5.4) memakai {@code klaimParams} snapshot di sertifikat. Tanggal pengajuan =
 * hari ini (WIB).
 */
@Service
public class ValidasiKlaimService {

	private final SertifikatRefRepository sertifikatRepository;
	private final KlaimRulesEngine engine;
	private final JsonMapper mapper;
	private final Clock clock;

	public ValidasiKlaimService(SertifikatRefRepository sertifikatRepository, KlaimRulesEngine engine,
			JsonMapper mapper, Clock clock) {
		this.sertifikatRepository = sertifikatRepository;
		this.engine = engine;
		this.mapper = mapper;
		this.clock = clock;
	}

	public record HasilValidasi(SertifikatRef sertifikat, KeputusanKlaim keputusan) {
	}

	@Transactional(readOnly = true)
	public HasilValidasi validasi(KlaimRequest req) {
		SertifikatRef s = sertifikatRepository.findById(req.nomorSertifikat().trim())
			.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
					"Sertifikat " + req.nomorSertifikat() + " tidak ditemukan."));
		return new HasilValidasi(s, engine.evaluasi(fakta(s, req), params(s)));
	}

	KlaimFakta fakta(SertifikatRef s, KlaimRequest req) {
		return new KlaimFakta(s.getStatus(), s.getStatusIjk(), req.kolektibilitas(), req.hariTunggakan(),
				req.tanggalWanprestasi(), LocalDate.now(clock), req.outstandingPokok(), req.nilaiDiajukan(),
				s.getCoverage(), s.getNilaiPenjaminan());
	}

	public KlaimParams params(SertifikatRef s) {
		return mapper.readValue(s.getKlaimParams(), KlaimParams.class);
	}
}
