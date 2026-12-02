package id.co.pgi.onekafalah.originasi.domain.matriks;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * Satu level persetujuan. Serializable karena nantinya disimpan sebagai variabel Flowable ({@code levels}, dengan
 * {@code candidateGroups=${level.jabatan}}).
 */
public record LevelKewenangan(int level, String jabatan, BigDecimal nilaiMin) implements Serializable {
}
