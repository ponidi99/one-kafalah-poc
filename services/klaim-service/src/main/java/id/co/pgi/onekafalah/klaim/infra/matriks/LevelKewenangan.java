package id.co.pgi.onekafalah.klaim.infra.matriks;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.math.BigDecimal;

/** Item {@code GET /api/matriks/levels} originasi (docs/02 §1). */
@JsonIgnoreProperties(ignoreUnknown = true)
public record LevelKewenangan(Integer level, String jabatan, BigDecimal nilaiMin) {
}
