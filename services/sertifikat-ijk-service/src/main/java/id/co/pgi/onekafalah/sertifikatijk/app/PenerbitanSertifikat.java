package id.co.pgi.onekafalah.sertifikatijk.app;

import id.co.pgi.onekafalah.sertifikatijk.domain.tagihan.TagihanIjk;

/**
 * Hook penerbitan Sertifikat Kafalah setelah tagihan LUNAS, dipanggil dalam transaksi bayar yang sama.
 * Implementasi sebenarnya (nomor, PDF, outbox sertifikat.terbit + jurnal PENERIMAAN_IJK) dibuat di B3.
 */
public interface PenerbitanSertifikat {

	/** @return nomor sertifikat yang diterbitkan, atau {@code null} bila penerbitan belum tersedia */
	String terbitkan(TagihanIjk tagihan);
}
