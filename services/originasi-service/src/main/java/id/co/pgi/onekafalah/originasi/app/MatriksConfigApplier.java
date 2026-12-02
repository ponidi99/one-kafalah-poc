package id.co.pgi.onekafalah.originasi.app;

import id.co.pgi.onekafalah.originasi.domain.konfigurasi.KonfigurasiDraft;
import id.co.pgi.onekafalah.originasi.domain.konfigurasi.TipeKonfigurasi;
import id.co.pgi.onekafalah.originasi.domain.matriks.MatriksKewenangan;
import id.co.pgi.onekafalah.originasi.domain.pks.StatusVersi;
import id.co.pgi.onekafalah.originasi.infra.persistence.MatriksKewenanganRepository;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Approve draft matriks: baris aktif proses → NONAKTIF, baris draft disimpan sebagai versi baru (max+1). */
@Component
public class MatriksConfigApplier implements ConfigApplier {

	private final MatriksKewenanganRepository repository;
	private final MatriksService matriksService;
	private final JsonMapper mapper;

	public MatriksConfigApplier(MatriksKewenanganRepository repository, MatriksService matriksService,
			JsonMapper mapper) {
		this.repository = repository;
		this.matriksService = matriksService;
		this.mapper = mapper;
	}

	@Override
	public TipeKonfigurasi tipe() {
		return TipeKonfigurasi.MATRIKS;
	}

	@Override
	public Hasil terapkan(KonfigurasiDraft draft, String disetujuiOleh, OffsetDateTime waktu) {
		String proses = draft.getReferensi();
		String sebelum = mapper.writeValueAsString(matriksService.snapshot(proses));
		int versiBaru = repository.maxVersi(proses) + 1;

		repository.nonaktifkan(proses);
		List<MatriksKewenangan> baru = new ArrayList<>();
		for (JsonNode b : mapper.readTree(draft.getPayload()).get("baris")) {
			baru.add(new MatriksKewenangan(proses, versiBaru, b.get("level").asInt(), b.get("jabatan").asString(),
					b.get("nilaiMin").decimalValue(), StatusVersi.AKTIF));
		}
		repository.saveAll(baru);
		return new Hasil(proses, versiBaru, sebelum,
				mapper.writeValueAsString(new MatriksService.Snapshot(proses, versiBaru,
						baru.stream().map(MatriksKewenangan::toLevel).toList())));
	}
}
