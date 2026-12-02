package id.co.pgi.onekafalah.originasi.app;

import id.co.pgi.onekafalah.originasi.domain.pks.PksParams;
import id.co.pgi.onekafalah.originasi.infra.ijk.SertifikatIjkClient;
import id.co.pgi.onekafalah.originasi.infra.ijk.SertifikatIjkClient.HitungRequest;
import id.co.pgi.onekafalah.originasi.infra.ijk.SertifikatIjkClient.HitungResponse;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Preview permohonan (docs/01 §4 UC1 langkah 2): params PKS versi aktif → {@code sertifikat-ijk /api/ijk/hitung}, tanpa
 * menyimpan apa pun. Sengaja tidak transaksional agar koneksi DB tidak tertahan selama panggilan HTTP.
 */
@Service
public class PreviewPermohonanService {

	private final PksService pksService;
	private final SertifikatIjkClient ijkClient;
	private final JsonMapper mapper;

	public PreviewPermohonanService(PksService pksService, SertifikatIjkClient ijkClient, JsonMapper mapper) {
		this.pksService = pksService;
		this.ijkClient = ijkClient;
		this.mapper = mapper;
	}

	public record PreviewInput(Long pksId, BigDecimal plafond, Integer tenorBulan, BigDecimal marginPerTahun) {
	}

	public record PreviewHasil(Long pksId, String nomorPks, Integer pksVersi, String jenis, BigDecimal plafond,
			Integer tenorBulan, BigDecimal nilaiPenjaminan, BigDecimal ijk, BigDecimal biayaMeterai,
			BigDecimal biayaAdministrasi, BigDecimal serviceCharge, List<HitungResponse.JadwalBulan> jadwal) {
	}

	public PreviewHasil preview(PreviewInput in) {
		PksService.PksAktif aktif = pksService.aktif(in.pksId());
		PksParams p = params(aktif);
		HitungResponse h = hitung(aktif, p, in);
		return new PreviewHasil(aktif.pksId(), aktif.nomorPks(), aktif.versi(), p.jenisUntuk(in.plafond()),
				in.plafond(), in.tenorBulan(), h.nilaiPenjaminan(), h.ijk(), h.biayaMeterai(), h.biayaAdministrasi(),
				h.serviceCharge(), h.jadwal());
	}

	PksParams params(PksService.PksAktif aktif) {
		return mapper.treeToValue(aktif.params(), PksParams.class);
	}

	/**
	 * Panggil engine IJK dengan params PKS versi {@code aktif}. Dipakai preview dan submit (snapshot versi yang sama
	 * dengan yang disimpan di permohonan).
	 */
	HitungResponse hitung(PksService.PksAktif aktif, PksParams p, PreviewInput in) {
		// Aturan docs/02 §2: skemaAngsuran wajib bila OUTSTANDING; marginPerTahun wajib bila skema ANUITAS.
		boolean outstanding = p.metodeIjk() == PksParams.MetodeIjk.OUTSTANDING;
		if (outstanding && p.skemaAngsuran() == null) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Parameter PKS " + aktif.nomorPks()
					+ " tidak lengkap: skemaAngsuran wajib untuk metode OUTSTANDING.");
		}
		if (outstanding && p.skemaAngsuran() == PksParams.SkemaAngsuran.ANUITAS && in.marginPerTahun() == null) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
					"marginPerTahun wajib diisi: PKS " + aktif.nomorPks() + " memakai skema ANUITAS.");
		}
		return ijkClient.hitung(new HitungRequest(in.plafond(), in.tenorBulan(), in.marginPerTahun(),
				new HitungRequest.Params(p.coverage(), p.metodeIjk(), outstanding ? p.skemaAngsuran() : null,
						p.tarifIjkPerTahun(), p.biayaMeterai(), p.biayaAdministrasi())));
	}
}
