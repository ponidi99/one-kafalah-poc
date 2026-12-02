package id.co.pgi.onekafalah.originasi.api;

import id.co.pgi.onekafalah.originasi.domain.integrasi.IntegrasiGagalException;
import id.co.pgi.onekafalah.originasi.infra.web.CorrelationIdFilter;
import jakarta.validation.ConstraintViolationException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Semua error dikembalikan sebagai RFC 7807 ({@code application/problem+json}), lihat docs/02-API-EVENTS.md.
 * Exception standar Spring MVC (404, 405, body tidak terbaca, {@code ResponseStatusException}, ...) ditangani
 * {@link ResponseEntityExceptionHandler}; setiap ProblemDetail diberi {@code correlationId} dan {@code timestamp}.
 */
@RestControllerAdvice
public class ProblemDetailsHandler extends ResponseEntityExceptionHandler {

	private static final Logger log = LoggerFactory.getLogger(ProblemDetailsHandler.class);

	@Override
	protected @Nullable ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
			HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, "Data permintaan tidak valid.");
		problem.setTitle("Validasi gagal");
		List<Map<String, String>> errors = ex.getBindingResult().getFieldErrors().stream()
			.map(fe -> Map.of("field", fe.getField(), "message", String.valueOf(fe.getDefaultMessage())))
			.toList();
		problem.setProperty("errors", errors);
		return handleExceptionInternal(ex, problem, headers, status, request);
	}

	@ExceptionHandler(ConstraintViolationException.class)
	public ResponseEntity<Object> handleConstraintViolation(ConstraintViolationException ex, WebRequest request) {
		ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Data permintaan tidak valid.");
		problem.setTitle("Validasi gagal");
		List<Map<String, String>> errors = ex.getConstraintViolations().stream()
			.map(v -> Map.of("field", String.valueOf(v.getPropertyPath()), "message", v.getMessage()))
			.toList();
		problem.setProperty("errors", errors);
		return createResponseEntity(problem, new HttpHeaders(), HttpStatus.BAD_REQUEST, request);
	}

	@ExceptionHandler(DataIntegrityViolationException.class)
	public ResponseEntity<Object> handleDataIntegrity(DataIntegrityViolationException ex, WebRequest request) {
		log.warn("Pelanggaran integritas data: {}", ex.getMostSpecificCause().getMessage());
		ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
				"Data bertentangan dengan data yang sudah ada.");
		problem.setTitle("Konflik data");
		return createResponseEntity(problem, new HttpHeaders(), HttpStatus.CONFLICT, request);
	}

	@ExceptionHandler(IntegrasiGagalException.class)
	public ResponseEntity<Object> handleIntegrasiGagal(IntegrasiGagalException ex, WebRequest request) {
		ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_GATEWAY, ex.getMessage());
		problem.setTitle("Integrasi gagal");
		problem.setProperty("kodeKoneksi", ex.getKodeKoneksi());
		return createResponseEntity(problem, new HttpHeaders(), HttpStatus.BAD_GATEWAY, request);
	}

	/** Fallback: detail internal hanya di log (dengan correlation id), tidak dikirim ke klien. */
	@ExceptionHandler(Exception.class)
	public ResponseEntity<Object> handleUnexpected(Exception ex, WebRequest request) {
		log.error("Error tak terduga", ex);
		ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR,
				"Terjadi kesalahan internal. Sebutkan correlationId saat melapor.");
		problem.setTitle("Kesalahan internal");
		return createResponseEntity(problem, new HttpHeaders(), HttpStatus.INTERNAL_SERVER_ERROR, request);
	}

	@Override
	protected ResponseEntity<Object> createResponseEntity(@Nullable Object body, HttpHeaders headers,
			HttpStatusCode statusCode, WebRequest request) {
		if (body instanceof ProblemDetail problem) {
			String correlationId = CorrelationIdFilter.current();
			if (correlationId != null) {
				problem.setProperty("correlationId", correlationId);
			}
			problem.setProperty("timestamp", OffsetDateTime.now());
		}
		return super.createResponseEntity(body, headers, statusCode, request);
	}
}
