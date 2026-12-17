package web.com.auth.config;

import web.com.auth.vendorapproval.application.VendorApprovalProperties;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

/**
 * Kafka producer của AUTH-SERVICE (chỉ publish, không consume).
 * Producer factory / KafkaTemplate dùng auto-config của Spring Boot (xem {@code spring.kafka.*}),
 * value gửi dạng JSON string → không có type header, giống quy ước Saga của order/product.
 */
@Configuration
@EnableConfigurationProperties(VendorApprovalProperties.class)
public class KafkaProducerConfig {

    @Bean
    public NewTopic vendorApprovalTopic(VendorApprovalProperties props) {
        return TopicBuilder.name(props.getTopic()).partitions(3).replicas(1).build();
    }
}
