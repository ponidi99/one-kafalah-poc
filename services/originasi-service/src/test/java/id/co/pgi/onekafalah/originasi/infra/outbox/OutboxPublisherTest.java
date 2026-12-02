package id.co.pgi.onekafalah.originasi.infra.outbox;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import id.co.pgi.onekafalah.originasi.infra.persistence.OutboxEventRepository;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import tools.jackson.databind.json.JsonMapper;

class OutboxPublisherTest {

	private final OutboxEventRepository repository = mock();
	@SuppressWarnings("unchecked")
	private final KafkaTemplate<String, String> kafka = mock(KafkaTemplate.class);
	private final OutboxPublisher publisher = new OutboxPublisher(repository, kafka, JsonMapper.builder().build(),
			Clock.systemUTC());

	private static OutboxEvent event(String kunci) {
		return new OutboxEvent(UUID.randomUUID(), "config.changed", kunci,
				"{\"eventType\":\"ConfigChanged\",\"correlationId\":\"cid-" + kunci + "\",\"data\":{}}",
				OffsetDateTime.now());
	}

	@Test
	@SuppressWarnings("unchecked")
	void terkirimDitandaiDanGagalTetapBaru() {
		OutboxEvent gagal = event("A");
		OutboxEvent sukses = event("B");
		when(repository.ambilBatchBaru(OutboxPublisher.BATAS_BATCH)).thenReturn(List.of(gagal, sukses));
		when(kafka.send(any(ProducerRecord.class))).thenAnswer(i -> {
			ProducerRecord<String, String> r = i.getArgument(0);
			return "A".equals(r.key()) ? CompletableFuture.failedFuture(new RuntimeException("broker mati"))
					: CompletableFuture.completedFuture(mock(SendResult.class));
		});

		publisher.publikasikan();

		assertThat(gagal.getStatus()).isEqualTo(OutboxEvent.BARU);
		assertThat(gagal.getTerkirimPada()).isNull();
		assertThat(sukses.getStatus()).isEqualTo(OutboxEvent.TERKIRIM);
		assertThat(sukses.getTerkirimPada()).isNotNull();

		ArgumentCaptor<ProducerRecord<String, String>> rec = ArgumentCaptor.forClass(ProducerRecord.class);
		org.mockito.Mockito.verify(kafka, org.mockito.Mockito.times(2)).send(rec.capture());
		ProducerRecord<String, String> kirimB = rec.getAllValues().get(1);
		assertThat(kirimB.topic()).isEqualTo("config.changed");
		assertThat(kirimB.value()).isEqualTo(sukses.getPayload());
		assertThat(new String(kirimB.headers().lastHeader("X-Correlation-Id").value(), StandardCharsets.UTF_8))
			.isEqualTo("cid-B");
	}
}
