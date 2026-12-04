package id.co.pgi.onekafalah.klaim.infra.workflow;

import id.co.pgi.onekafalah.klaim.domain.persetujuan.Keputusan;
import id.co.pgi.onekafalah.klaim.infra.matriks.LevelKewenangan;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.flowable.engine.HistoryService;
import org.flowable.engine.RuntimeService;
import org.flowable.engine.TaskService;
import org.flowable.task.api.Task;
import org.springframework.stereotype.Component;

/**
 * Adapter Flowable untuk proses {@code persetujuanKlaim} (processes/persetujuanKlaim.bpmn20.xml), pola sama dengan
 * PersetujuanWorkflow originasi. Semua panggilan ikut transaksi Spring pemanggil (Flowable memakai DataSource dan
 * transaction manager yang sama dengan JPA).
 */
@Component
public class PersetujuanKlaimWorkflow {

	public static final String PROCESS_KEY = "persetujuanKlaim";
	static final String VAR_LEVELS = "levels";
	static final String VAR_LEVEL = "level";
	static final String VAR_KEPUTUSAN = "keputusan";
	static final String VAR_KLAIM_ID = "klaimId";
	static final String VAR_NOMOR = "nomorKlaim";
	static final String VAR_NILAI = "nilaiKlaim";

	private final RuntimeService runtimeService;
	private final TaskService taskService;
	private final HistoryService historyService;
	private final ZoneId zona;

	public PersetujuanKlaimWorkflow(RuntimeService runtimeService, TaskService taskService,
			HistoryService historyService, Clock clock) {
		this.runtimeService = runtimeService;
		this.taskService = taskService;
		this.historyService = historyService;
		this.zona = clock.getZone();
	}

	/** Tugas aktif = satu level yang sedang menunggu keputusan. */
	public record TugasAktif(String taskId, String processInstanceId, Long klaimId, String nomorKlaim, Integer level,
			String jabatan, BigDecimal nilaiKlaim, OffsetDateTime dibuatPada) {
	}

	/**
	 * Mulai proses; {@code levels} dari matriks KLAIM aktif saat ini (level dihitung saat proses dimulai). Level
	 * disimpan sebagai List&lt;Map&gt; (Serializable, tanpa kelas aplikasi) agar {@code ${level.jabatan}} terbaca.
	 */
	public String mulai(Long klaimId, String nomorKlaim, BigDecimal nilaiKlaim, List<LevelKewenangan> levels) {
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
		vars.put(VAR_KLAIM_ID, klaimId);
		vars.put(VAR_NOMOR, nomorKlaim);
		vars.put(VAR_NILAI, nilaiKlaim);
		return runtimeService.startProcessInstanceByKey(PROCESS_KEY, String.valueOf(klaimId), vars).getId();
	}

	/** Inbox: tugas persetujuanKlaim yang candidate group-nya = role, terlama dulu. */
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

	/** Selesaikan tugas. {@code true} bila proses sudah berakhir (TOLAK, atau SETUJU di level terakhir). */
	public boolean selesaikan(TugasAktif tugas, Keputusan keputusan) {
		taskService.complete(tugas.taskId(), Map.of(VAR_KEPUTUSAN, keputusan.name()));
		return runtimeService.createProcessInstanceQuery().processInstanceId(tugas.processInstanceId()).count() == 0;
	}

	/** Reset demo: hapus semua instance persetujuanKlaim (berjalan dan riwayat). @return jumlah instance berjalan */
	public int hapusSemua(String alasan) {
		int n = 0;
		for (var pi : runtimeService.createProcessInstanceQuery().processDefinitionKey(PROCESS_KEY).list()) {
			runtimeService.deleteProcessInstance(pi.getId(), alasan);
			n++;
		}
		for (var hpi : historyService.createHistoricProcessInstanceQuery().processDefinitionKey(PROCESS_KEY).list()) {
			historyService.deleteHistoricProcessInstance(hpi.getId());
		}
		return n;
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
		Object id = pv.get(VAR_KLAIM_ID);
		return new TugasAktif(t.getId(), t.getProcessInstanceId(), id instanceof Number n ? n.longValue() : null,
				(String) pv.get(VAR_NOMOR), nomorLevel, jabatan, (BigDecimal) pv.get(VAR_NILAI),
				t.getCreateTime() == null ? null : OffsetDateTime.ofInstant(t.getCreateTime().toInstant(), zona));
	}
}
