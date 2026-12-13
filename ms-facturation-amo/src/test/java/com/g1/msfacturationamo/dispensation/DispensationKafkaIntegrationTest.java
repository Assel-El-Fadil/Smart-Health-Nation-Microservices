package com.g1.msfacturationamo.dispensation;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.g1.msfacturationamo.integration.HttpIdentityInsClient;
import com.g1.msfacturationamo.support.TestKafka;
import com.g1.msfacturationamo.support.TestPostgres;
import com.g1.msfacturationamo.web.dto.InsEligibility;
import com.g1.msfacturationamo.web.dto.PrescriptionVerification;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.test.utils.KafkaTestUtils;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@SpringBootTest(properties = {
        "eureka.client.enabled=false",
        "facturation.kafka.enabled=true",
        "facturation.kafka.dispensation.enabled=true",
        "facturation.kafka.dispensation.topics=it.g2.dispensation",
        "facturation.kafka.dispensation.group-id=it.g1.dispensation",
        "facturation.kafka.dispensation.offset-reset=earliest",
        "facturation.kafka.dispensation.dlt=it.g1.dispensation.rejetee",
        "facturation.kafka.relay.fixed-delay-ms=200"
})
@Import(DispensationKafkaIntegrationTest.Topics.class)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@EnabledIf(value = "com.g1.msfacturationamo.support.TestKafka#available", disabledReason = TestKafka.DISABLED_REASON)
class DispensationKafkaIntegrationTest {
    @Autowired private KafkaTemplate<String, String> kafka;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private ObjectMapper json;
    @MockitoBean private DispensationMachineClient machine;
    @MockitoBean private HttpIdentityInsClient identity;

    @DynamicPropertySource
    static void containers(DynamicPropertyRegistry registry) {
        TestPostgres.register(registry);
        TestKafka.register(registry);
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class Topics {
        @Bean NewTopic testDispensationTopic() {
            return TopicBuilder.name("it.g2.dispensation").partitions(1).replicas(1).build();
        }
    }

    @Test
    void brokerReceivesOneValidatedFseForTwoDeliveriesAndRejectsAnIncompleteEvent() throws Exception {
        String ins = "INS-MA-2026-77120345";
        String lineId = UUID.randomUUID() + "-1";
        String payload = DispensationConsumerTest.EVENT.replace("dispense-41-1", lineId);
        when(machine.token()).thenReturn("jeton-de-test");
        when(identity.verify(ins, "jeton-de-test")).thenReturn(new InsEligibility(ins, "QUALIFIEE", true, "CNSS", false));
        when(machine.verify(ins, "pres-108", "jeton-de-test")).thenReturn(new PrescriptionVerification(true, null));

        var output = new TopicPartition("fse.validee", 0);
        var rejected = new TopicPartition("it.g1.dispensation.rejetee", 0);
        try (var events = reader(output); var rejectedEvents = reader(rejected)) {
            kafka.send("it.g2.dispensation", "pres-108", payload).get();
            kafka.send("it.g2.dispensation", "pres-108", payload).get();
            kafka.send("it.g2.dispensation", "pres-108", payload.replace("urn:g1:produit", "urn:g2:internal")).get();

            var result = KafkaTestUtils.getSingleRecord(rejectedEvents, rejected.topic(), Duration.ofSeconds(25));
            var rejection = json.readTree(result.value());
            assertThat(rejection.path("reason").asText()).isEqualTo("IllegalArgumentException");
            assertThat(rejection.path("topic").asText()).isEqualTo("it.g2.dispensation");
            assertThat(result.value()).doesNotContain(ins, lineId);

            var published = KafkaTestUtils.getSingleRecord(events, output.topic(), Duration.ofSeconds(25));
            var event = json.readTree(published.value());
            assertThat(event.path("dispensation_id").asText()).isEqualTo(lineId);
            assertThat(event.path("type_fse").asText()).isEqualTo("PHARMACY");
            assertThat(jdbc.queryForObject("select count(*) from fse_pharmacy where dispensation_id = ?",
                    Integer.class, lineId)).isEqualTo(1);
            assertThat(jdbc.queryForObject("select count(*) from outbox_event where aggregate_id = ?",
                    Integer.class, event.path("fse_id").asText())).isEqualTo(1);
            verify(machine).token();
        } finally {
            jdbc.update("delete from outbox_event where aggregate_id in "
                    + "(select fse_id from fse_pharmacy where dispensation_id = ?)", lineId);
            jdbc.update("delete from fse_pharmacy where dispensation_id = ?", lineId);
        }
    }

    private KafkaConsumer<String, String> reader(TopicPartition partition) {
        var consumer = new KafkaConsumer<String, String>(Map.of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, TestKafka.bootstrapServers(),
                ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class,
                ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class));
        consumer.assign(List.of(partition));
        consumer.seekToEnd(List.of(partition));
        consumer.position(partition);
        return consumer;
    }
}
