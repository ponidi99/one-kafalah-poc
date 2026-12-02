package id.co.pgi.onekafalah.sertifikatijk.domain.jurnal;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Mapping COA dummy per jenis jurnal ({@code onekafalah.coa.*} di application.yml, nilai dari docs/02 §4). */
@ConfigurationProperties("onekafalah.coa")
public record CoaProperties(Pasangan piutangIjk, Pasangan penerimaanIjk) {

	public record Akun(String kode, String nama) {
	}

	public record Pasangan(Akun debit, Akun kredit) {
	}

	public Pasangan untuk(JenisTransaksi jenis) {
		return switch (jenis) {
			case PIUTANG_IJK -> piutangIjk;
			case PENERIMAAN_IJK -> penerimaanIjk;
		};
	}
}
