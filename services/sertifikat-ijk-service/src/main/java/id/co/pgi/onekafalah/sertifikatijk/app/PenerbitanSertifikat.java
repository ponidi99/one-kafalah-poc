package id.co.pgi.onekafalah.sertifikatijk.app;

import id.co.pgi.onekafalah.sertifikatijk.domain.tagihan.TagihanIjk;

/**
 * Hook penerbitan Sertifikat Kafalah setelah tagihan LUNAS, dipanggil dalam transaksi bayar yang sama: gagal terbit
 * → bayar ikut di-rollback (tagihan tetap BELUM_BAYAR).
 */
public interface PenerbitanSertifikat {

	/** @return nomor sertifikat yang diterbitkan (atau yang sudah ada untuk tagihan ini) */
	String terbitkan(TagihanIjk tagihan);
}
