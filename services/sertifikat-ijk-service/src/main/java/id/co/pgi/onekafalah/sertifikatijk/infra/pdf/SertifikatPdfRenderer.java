package id.co.pgi.onekafalah.sertifikatijk.infra.pdf;

import id.co.pgi.onekafalah.sertifikatijk.domain.sertifikat.Sertifikat;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import net.sf.jasperreports.engine.JREmptyDataSource;
import net.sf.jasperreports.engine.JRException;
import net.sf.jasperreports.engine.JRParameter;
import net.sf.jasperreports.engine.JasperCompileManager;
import net.sf.jasperreports.engine.JasperFillManager;
import net.sf.jasperreports.engine.JasperPrint;
import net.sf.jasperreports.engine.JasperReport;
import net.sf.jasperreports.export.SimpleExporterInput;
import net.sf.jasperreports.export.SimpleOutputStreamExporterOutput;
import net.sf.jasperreports.pdf.JRPdfExporter;
import net.sf.jasperreports.pdf.SimplePdfExporterConfiguration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * PDF Sertifikat Kafalah dengan JasperReports 7. Template {@code reports/sertifikat_kafalah.jrxml} dikompilasi sekali
 * (bean singleton dibuat saat startup) dan {@link JasperReport} di-cache; tiap permintaan hanya fill + export.
 * Template gagal dikompilasi → aplikasi gagal start (lebih baik terlihat di rollout daripada saat demo).
 */
@Component
public class SertifikatPdfRenderer {

	private static final Logger log = LoggerFactory.getLogger(SertifikatPdfRenderer.class);
	static final String TEMPLATE = "reports/sertifikat_kafalah.jrxml";
	static final String AKAD = "Kafalah bil Ujrah";
	private static final Locale ID = Locale.forLanguageTag("id-ID");
	private static final ZoneId WIB = ZoneId.of("Asia/Jakarta");
	private static final DateTimeFormatter TANGGAL = DateTimeFormatter.ofPattern("d MMMM yyyy", ID);

	private final JasperReport report;

	public SertifikatPdfRenderer() {
		long mulai = System.nanoTime();
		try (InputStream in = getClass().getClassLoader().getResourceAsStream(TEMPLATE)) {
			if (in == null) {
				throw new IllegalStateException("Template " + TEMPLATE + " tidak ada di classpath");
			}
			this.report = JasperCompileManager.compileReport(in);
		}
		catch (IOException ex) {
			throw new UncheckedIOException(ex);
		}
		catch (JRException ex) {
			throw new IllegalStateException("Template " + TEMPLATE + " gagal dikompilasi: " + ex.getMessage(), ex);
		}
		log.info("Template {} dikompilasi dalam {} ms", TEMPLATE, (System.nanoTime() - mulai) / 1_000_000);
	}

	public byte[] render(Sertifikat s) {
		try {
			JasperPrint print = JasperFillManager.fillReport(report, parameter(s), new JREmptyDataSource(1));
			ByteArrayOutputStream out = new ByteArrayOutputStream(64 * 1024);
			JRPdfExporter exporter = new JRPdfExporter();
			exporter.setExporterInput(new SimpleExporterInput(print));
			exporter.setExporterOutput(new SimpleOutputStreamExporterOutput(out));
			SimplePdfExporterConfiguration config = new SimplePdfExporterConfiguration();
			config.setMetadataTitle("Sertifikat Kafalah " + s.getNomor());
			config.setMetadataSubject("Dokumen POC – data dummy");
			config.setMetadataCreator("One Kafalah POC");
			exporter.setConfiguration(config);
			exporter.exportReport();
			return out.toByteArray();
		}
		catch (JRException ex) {
			throw new IllegalStateException("PDF sertifikat " + s.getNomor() + " gagal dibuat: " + ex.getMessage(), ex);
		}
	}

	static Map<String, Object> parameter(Sertifikat s) {
		Map<String, Object> p = new HashMap<>();
		p.put(JRParameter.REPORT_LOCALE, ID);
		p.put("NOMOR", s.getNomor());
		p.put("AKAD", AKAD);
		p.put("MAKFUL_LAHU", s.getNamaMitra() != null ? s.getNamaMitra() : "Mitra PKS #" + s.getPksId());
		p.put("NOMOR_PKS", (s.getNomorPks() != null ? s.getNomorPks() : "PKS #" + s.getPksId()) + " (versi "
				+ s.getPksVersi() + ")");
		p.put("TERJAMIN", s.getNamaTerjamin());
		p.put("NIK_CIF", s.getNik() + " / " + (s.getCif() != null ? s.getCif() : "-"));
		p.put("NOMOR_PERMOHONAN", s.getNomorPermohonan());
		p.put("PLAFOND", rupiah(s.getPlafond()));
		p.put("NILAI_PENJAMINAN", rupiah(s.getNilaiPenjaminan()));
		p.put("COVERAGE", persen(s.getCoverage()));
		p.put("JANGKA_WAKTU", s.getTenorBulan() + " bulan");
		p.put("PERIODE", tanggal(s.getTanggalMulai()) + " s.d. " + tanggal(s.getTanggalAkhir()));
		p.put("IJK", rupiah(s.getIjk()) + " (" + s.getStatusIjk() + ")");
		LocalDate terbit = s.getDiterbitkanPada().atZoneSameInstant(WIB).toLocalDate();
		p.put("TANGGAL_TERBIT", tanggal(terbit));
		p.put("TEMPAT_TANGGAL", "Cabang " + s.getKodeCabang() + ", " + tanggal(terbit));
		return p;
	}

	/** {@code Rp 1.234.567} – dibulatkan HALF_UP ke rupiah utuh hanya untuk tampilan. */
	static String rupiah(BigDecimal nilai) {
		DecimalFormat f = new DecimalFormat("#,##0", DecimalFormatSymbols.getInstance(ID));
		return "Rp " + f.format(nilai.setScale(0, RoundingMode.HALF_UP));
	}

	static String persen(BigDecimal rasio) {
		return rasio.movePointRight(2).stripTrailingZeros().toPlainString().replace('.', ',') + "%";
	}

	static String tanggal(LocalDate t) {
		return TANGGAL.format(t);
	}
}
