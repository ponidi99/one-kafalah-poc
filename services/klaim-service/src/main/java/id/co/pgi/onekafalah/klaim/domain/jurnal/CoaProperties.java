package id.co.pgi.onekafalah.klaim.domain.jurnal;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Mapping COA dummy per jenis jurnal ({@code onekafalah.coa.*} di application.yml, nilai dari docs/02 §4). */
@ConfigurationProperties("onekafalah.coa")
public record CoaProperties(Pasangan utangKlaim) {

	public record Akun(String kode, String nama) {
	}

	public record Pasangan(Akun debit, Akun kredit) {
	}

	public Pasangan untuk(JenisTransaksi jenis) {
		return switch (jenis) {
			case UTANG_KLAIM -> utangKlaim;
		};
	}
}
