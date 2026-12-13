package com.g1.msfacturationamo.config;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.g1.msfacturationamo.dispensation.DispensationConsumer;
import com.g1.msfacturationamo.dispensation.DispensationMachineClient;
import com.g1.msfacturationamo.integration.HttpIdentityInsClient;
import com.g1.msfacturationamo.service.PostFsePharmacyService;
import com.g1.msfacturationamo.web.ApiException;
import jakarta.validation.Validator;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.kafka.ConcurrentKafkaListenerContainerFactoryConfigurer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.ContainerProperties;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;
import org.springframework.web.client.RestClient;

import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(prefix = "facturation.kafka", name = {"enabled", "dispensation.enabled"}, havingValue = "true")
public class DispensationKafkaConfiguration {

    @Bean
    DispensationMachineClient dispensationMachineClient(
            @Qualifier("identityRestClient") RestClient rest,
            @Value("${facturation.kafka.dispensation.token-url}") String tokenUrl,
            @Value("${facturation.kafka.dispensation.client-id}") String clientId,
            @Value("${facturation.kafka.dispensation.client-secret}") String clientSecret,
            @Value("${facturation.kafka.dispensation.dpi-url}") String dpiUrl) {
        return new DispensationMachineClient(rest, tokenUrl, clientId, clientSecret, dpiUrl);
    }

    @Bean
    DispensationConsumer dispensationConsumer(ObjectMapper mapper, Validator validator,
            DispensationMachineClient machine, HttpIdentityInsClient identity, PostFsePharmacyService service) {
        return new DispensationConsumer(mapper, validator, machine, identity, service);
    }

    @Bean
    NewTopic dispensationDltTopic(@Value("${facturation.kafka.dispensation.dlt}") String topic,
                                  FacturationKafkaProperties properties) {
        return TopicBuilder.name(topic).partitions(1).replicas(properties.topics().replicas()).build();
    }

    @Bean
    ConcurrentKafkaListenerContainerFactory<Object, Object> dispensationKafkaListenerContainerFactory(
            ConcurrentKafkaListenerContainerFactoryConfigurer configurer,
            ConsumerFactory<Object, Object> consumers, KafkaTemplate<String, String> kafka,
            ObjectMapper mapper, FacturationKafkaProperties properties,
            @Value("${facturation.kafka.dispensation.dlt}") String dlt) {
        var factory = new ConcurrentKafkaListenerContainerFactory<Object, Object>();
        configurer.configure(factory, consumers);
        factory.getContainerProperties().setAckMode(ContainerProperties.AckMode.RECORD);
        var backoff = new FixedBackOff(properties.consumer().retryIntervalMs(), properties.consumer().maxRetries());
        var handler = new DefaultErrorHandler((record, failure) -> {
            Throwable cause = failure.getCause() == null ? failure : failure.getCause();
            String reason = cause instanceof ApiException api ? api.getCode() : cause.getClass().getSimpleName();
            // Garder la position Kafka et une raison technique, sans copier le dossier patient ni les en-têtes.
            var metadata = Map.of("topic", record.topic(), "partition", record.partition(),
                    "offset", record.offset(), "reason", reason);
            try {
                kafka.send(dlt, mapper.writeValueAsString(metadata)).get(6, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Publication du rejet interrompue.", e);
            } catch (JsonProcessingException | ExecutionException | TimeoutException e) {
                throw new IllegalStateException("Publication du rejet indisponible.", e);
            }
        }, backoff);
        handler.addNotRetryableExceptions(IllegalArgumentException.class);
        factory.setCommonErrorHandler(handler);
        return factory;
    }
}
