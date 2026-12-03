package id.co.pgi.onekafalah.klaim.infra.pdf;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import net.sf.jasperreports.engine.JREmptyDataSource;
import net.sf.jasperreports.engine.JRException;
import net.sf.jasperreports.engine.JRParameter;
import net.sf.jasperreports.engine.JasperCompileManager;
import net.sf.jasperreports.engine.JasperFillManager;
import net.sf.jasperreports.engine.JasperPrint;
import net.sf.jasperreports.engine.JasperReport;
import net.sf.jasperreports.pdf.JRPdfExporter;
import net.sf.jasperreports.pdf.SimplePdfExporterConfiguration;
import net.sf.jasperreports.export.SimpleExporterInput;
import net.sf.jasperreports.export.SimpleOutputStreamExporterOutput;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * PDF SK Klaim dengan JasperReports 7 (pola sama dengan SertifikatPdfRenderer di sertifikat-ijk). Template
 * {@code reports/sk_klaim.jrxml} dikompilasi sekali saat startup dan di-cache; tiap permintaan hanya fill + export.
 */
@Component
public class SkKlaimPdfRenderer {

	private static final Logger log = LoggerFactory.getLogger(SkKlaimPdfRenderer.class);
	static final String TEMPLATE = "reports/sk_klaim.jrxml";
	private static final Locale ID = Locale.forLanguageTag("id-ID");
	private static final DateTimeFormatter TANGGAL = DateTimeFormatter.ofPattern("d MMMM yyyy", ID);

	private final JasperReport report;

	public SkKlaimPdfRenderer() {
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

	public byte[] render(SkKlaimData d) {
		try {
			JasperPrint print = JasperFillManager.fillReport(report, parameter(d), new JREmptyDataSource(1));
			ByteArrayOutputStream out = new ByteArrayOutputStream(64 * 1024);
			JRPdfExporter exporter = new JRPdfExporter();
			exporter.setExporterInput(new SimpleExporterInput(print));
			exporter.setExporterOutput(new SimpleOutputStreamExporterOutput(out));
			SimplePdfExporterConfiguration config = new SimplePdfExporterConfiguration();
			config.setMetadataTitle("SK Klaim " + d.nomorSk());
			config.setMetadataSubject("Dokumen POC – data dummy");
			config.setMetadataCreator("One Kafalah POC");
			exporter.setConfiguration(config);
			exporter.exportReport();
			return out.toByteArray();
		}
		catch (JRException ex) {
			throw new IllegalStateException("PDF SK klaim " + d.nomorSk() + " gagal dibuat: " + ex.getMessage(), ex);
		}
	}

	static Map<String, Object> parameter(SkKlaimData d) {
		Map<String, Object> p = new HashMap<>();
		p.put(JRParameter.REPORT_LOCALE, ID);
		p.put("NOMOR_SK", d.nomorSk());
		p.put("NOMOR_KLAIM", d.nomorKlaim());
		p.put("NOMOR_SERTIFIKAT", d.nomorSertifikat());
		p.put("TERJAMIN", d.namaTerjamin() + " (NIK " + d.nik() + ")");
		p.put("ASAL_DATA", d.asalData());
		p.put("KOLEKTIBILITAS", String.valueOf(d.kolektibilitas()));
		p.put("HARI_TUNGGAKAN", d.hariTunggakan() + " hari");
		p.put("TANGGAL_WANPRESTASI", tanggal(d.tanggalWanprestasi()));
		p.put("OUTSTANDING", rupiah(d.outstandingPokok()));
		p.put("COVERAGE", persen(d.coverage()));
		p.put("NILAI_PENJAMINAN", rupiah(d.nilaiPenjaminan()));
		p.put("NILAI_DIAJUKAN", rupiah(d.nilaiDiajukan()));
		p.put("NILAI_DISETUJUI", rupiah(d.nilaiDisetujui()));
		p.put("PERSETUJUAN", d.persetujuan().stream()
			.map(x -> "Level " + x.level() + " – " + x.jabatan() + ": " + x.keputusan() + " oleh " + x.diputusOleh())
			.collect(Collectors.joining("\n")));
		p.put("TEMPAT_TANGGAL", "Cabang " + d.kodeCabang() + ", " + tanggal(d.tanggalSk()));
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
