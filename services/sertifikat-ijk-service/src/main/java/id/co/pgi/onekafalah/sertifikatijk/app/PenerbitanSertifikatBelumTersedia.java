package id.co.pgi.onekafalah.sertifikatijk.app;

import id.co.pgi.onekafalah.sertifikatijk.domain.tagihan.TagihanIjk;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** Placeholder sampai B3: tidak menerbitkan apa pun. Hapus kelas ini saat implementasi B3 ditambahkan. */
@Component
class PenerbitanSertifikatBelumTersedia implements PenerbitanSertifikat {

	private static final Logger log = LoggerFactory.getLogger(PenerbitanSertifikatBelumTersedia.class);

	@Override
	public String terbitkan(TagihanIjk tagihan) {
		log.info("Tagihan {} LUNAS; penerbitan sertifikat belum tersedia (B3)", tagihan.getId());
		return null;
	}
}
