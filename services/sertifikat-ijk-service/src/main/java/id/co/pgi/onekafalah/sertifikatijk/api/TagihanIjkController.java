package id.co.pgi.onekafalah.sertifikatijk.api;

import id.co.pgi.onekafalah.sertifikatijk.api.dto.TagihanView;
import id.co.pgi.onekafalah.sertifikatijk.app.TagihanService;
import id.co.pgi.onekafalah.sertifikatijk.domain.tagihan.StatusTagihan;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Tagihan IJK + simulasi IFG Pay (docs/02 §2). */
@RestController
@RequestMapping("/api/tagihan-ijk")
public class TagihanIjkController {

	private final TagihanService tagihanService;

	public TagihanIjkController(TagihanService tagihanService) {
		this.tagihanService = tagihanService;
	}

	@GetMapping
	public List<TagihanView> daftar(@RequestParam(required = false) StatusTagihan status) {
		return tagihanService.daftar(status).stream().map(TagihanView::dari).toList();
	}

	/** 404 bila tidak ada, 409 bila sudah LUNAS. {@code nomorSertifikat} null sampai penerbitan (B3) tersedia. */
	@PostMapping("/{id}/bayar")
	public TagihanService.HasilBayar bayar(@PathVariable Long id) {
		return tagihanService.bayar(id);
	}
}
