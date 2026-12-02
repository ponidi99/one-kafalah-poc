package id.co.pgi.onekafalah.originasi.infra.kafka;

import id.co.pgi.onekafalah.originasi.app.OutboxWriter;
import id.co.pgi.onekafalah.originasi.app.PermohonanService;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

/** Topic milik originasi-service; dibuat KafkaAdmin saat start (Kafka POC single node, data di emptyDir). */
@Configuration(proxyBeanMethods = false)
public class KafkaTopicsConfig {

	@Bean
	NewTopic configChangedTopic() {
		return TopicBuilder.name(OutboxWriter.TOPIC_CONFIG_CHANGED).partitions(1).replicas(1).build();
	}

	@Bean
	NewTopic penjaminanDisetujuiTopic() {
		return TopicBuilder.name(PermohonanService.TOPIC_PENJAMINAN_DISETUJUI).partitions(1).replicas(1).build();
	}
}
