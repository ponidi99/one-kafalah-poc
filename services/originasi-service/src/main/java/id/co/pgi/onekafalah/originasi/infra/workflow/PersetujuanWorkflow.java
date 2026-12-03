package id.co.pgi.onekafalah.originasi.infra.workflow;

import id.co.pgi.onekafalah.originasi.domain.matriks.LevelKewenangan;
import id.co.pgi.onekafalah.originasi.domain.persetujuan.Keputusan;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.flowable.engine.RuntimeService;
import org.flowable.engine.TaskService;
import org.flowable.task.api.Task;
import org.springframework.stereotype.Component;

/**
 * Adapter Flowable untuk proses {@code persetujuanPenjaminan} (processes/persetujuanPenjaminan.bpmn20.xml). Semua
 * panggilan ikut transaksi Spring pemanggil (Flowable memakai DataSource dan transaction manager yang sama dengan JPA).
 */
@Component
public class PersetujuanWorkflow {

	public static final String PROCESS_KEY = "persetujuanPenjaminan";
	static final String VAR_LEVELS = "levels";
	static final String VAR_LEVEL = "level";
	static final String VAR_KEPUTUSAN = "keputusan";
	static final String VAR_PERMOHONAN_ID = "permohonanId";
	static final String VAR_NOMOR = "nomorPermohonan";
	static final String VAR_NILAI = "nilaiPenjaminan";

	private final RuntimeService runtimeService;
	private final TaskService taskService;
	private final ZoneId zona;

	public PersetujuanWorkflow(RuntimeService runtimeService, TaskService taskService, Clock clock) {
		this.runtimeService = runtimeService;
		this.taskService = taskService;
		this.zona = clock.getZone();
	}

	/** Tugas aktif = satu level yang sedang menunggu keputusan. */
	public record TugasAktif(String taskId, String processInstanceId, Long permohonanId, String nomorPermohonan,
			Integer level, String jabatan, BigDecimal nilaiPenjaminan, OffsetDateTime dibuatPada) {
	}

	/**
	 * Mulai proses; {@code levels} dari matriks aktif saat ini (docs/01 §6.2: level dihitung saat proses dimulai).
	 * Level disimpan sebagai List&lt;Map&gt; (Serializable, tanpa kelas aplikasi) agar {@code ${level.jabatan}} dapat
	 * dibaca dan variabel tetap terbaca setelah kelas domain berubah.
	 */
	public String mulai(Long permohonanId, String nomorPermohonan, BigDecimal nilaiPenjaminan,
			List<LevelKewenangan> levels) {
		ArrayList<Map<String, Object>> daftar = new ArrayList<>();
		for (LevelKewenangan l : levels) {
			HashMap<String, Object> m = new HashMap<>();
			m.put("level", l.level());
			m.put("jabatan", l.jabatan());
			m.put("nilaiMin", l.nilaiMin());
			daftar.add(m);
		}
		Map<String, Object> vars = new HashMap<>();
		vars.put(VAR_LEVELS, daftar);
		vars.put(VAR_PERMOHONAN_ID, permohonanId);
		vars.put(VAR_NOMOR, nomorPermohonan);
		vars.put(VAR_NILAI, nilaiPenjaminan);
		return runtimeService.startProcessInstanceByKey(PROCESS_KEY, String.valueOf(permohonanId), vars).getId();
	}

	/** Inbox: tugas proses persetujuanPenjaminan yang candidate group-nya = role, terlama dulu. */
	public List<TugasAktif> tugasUntuk(String role) {
		return taskService.createTaskQuery()
			.processDefinitionKey(PROCESS_KEY)
			.taskCandidateGroup(role)
			.includeProcessVariables()
			.orderByTaskCreateTime()
			.asc()
			.list()
			.stream()
			.map(this::view)
			.toList();
	}

	public Optional<TugasAktif> tugas(String taskId) {
		Task t = taskService.createTaskQuery()
			.taskId(taskId)
			.processDefinitionKey(PROCESS_KEY)
			.includeProcessVariables()
			.singleResult();
		return Optional.ofNullable(t).map(this::view);
	}

	/**
	 * Selesaikan tugas dengan keputusan. Mengembalikan {@code true} bila proses sudah berakhir (TOLAK, atau SETUJU di
	 * level terakhir).
	 */
	public boolean selesaikan(TugasAktif tugas, Keputusan keputusan) {
		taskService.complete(tugas.taskId(), Map.of(VAR_KEPUTUSAN, keputusan.name()));
		return runtimeService.createProcessInstanceQuery().processInstanceId(tugas.processInstanceId()).count() == 0;
	}

	private TugasAktif view(Task t) {
		Map<String, Object> pv = t.getProcessVariables();
		// `level` = elementVariable multi-instance, lokal di execution anak → baca lewat execution tugas.
		Object level = runtimeService.getVariable(t.getExecutionId(), VAR_LEVEL);
		Integer nomorLevel = null;
		String jabatan = null;
		if (level instanceof Map<?, ?> m) {
			nomorLevel = m.get("level") instanceof Number n ? n.intValue() : null;
			jabatan = m.get("jabatan") instanceof String s ? s : null;
		}
		Object id = pv.get(VAR_PERMOHONAN_ID);
		return new TugasAktif(t.getId(), t.getProcessInstanceId(), id instanceof Number n ? n.longValue() : null,
				(String) pv.get(VAR_NOMOR), nomorLevel, jabatan, (BigDecimal) pv.get(VAR_NILAI),
				t.getCreateTime() == null ? null : OffsetDateTime.ofInstant(t.getCreateTime().toInstant(), zona));
	}
}
