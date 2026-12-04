package id.co.pgi.onekafalah.originasi.domain.koneksi;

/** Nilai kolom {@code connection_registry.tipe}. */
public enum TipeKoneksi {
	REST, DATABASE, KAFKA_TOPIC;

	public static TipeKoneksi dari(String tipe) {
		return valueOf(tipe);
	}
}
