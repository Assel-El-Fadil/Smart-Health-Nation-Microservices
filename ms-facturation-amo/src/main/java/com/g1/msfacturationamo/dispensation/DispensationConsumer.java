package com.g1.msfacturationamo.dispensation;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.g1.msfacturationamo.integration.HttpIdentityInsClient;
import com.g1.msfacturationamo.service.PostFsePharmacyService;
import jakarta.validation.Validator;
import org.springframework.kafka.annotation.KafkaListener;

import java.time.DateTimeException;

public class DispensationConsumer {
    private final ObjectMapper reader;
    private final Validator validator;
    private final DispensationMachineClient machine;
    private final HttpIdentityInsClient identity;
    private final PostFsePharmacyService service;

    public DispensationConsumer(ObjectMapper mapper, Validator validator, DispensationMachineClient machine,
                                 HttpIdentityInsClient identity, PostFsePharmacyService service) {
        this.reader = mapper.copy().enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
                .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
        this.validator = validator;
        this.machine = machine;
        this.identity = identity;
        this.service = service;
    }

    @KafkaListener(topics = "#{'${facturation.kafka.dispensation.topics}'.split(',')}",
            groupId = "${facturation.kafka.dispensation.group-id}",
            containerFactory = "dispensationKafkaListenerContainerFactory",
            properties = "auto.offset.reset=${facturation.kafka.dispensation.offset-reset}")
    public void onMessage(String payload) {
        DispensationMessage message;
        try {
            message = DispensationMessage.read(reader.readTree(payload == null ? "" : payload));
        } catch (JsonProcessingException | IllegalArgumentException | DateTimeException | ArithmeticException e) {
            throw new IllegalArgumentException("Événement de dispensation invalide.");
        }
        var request = message.request();
        if (!validator.validate(request).isEmpty()) {
            throw new IllegalArgumentException("Données FSE pharmacie invalides.");
        }
        service.submitFromKafka(request, () -> {
            String token = machine.token();
            var eligibility = identity.verify(request.ins(), token);
            return new PostFsePharmacyService.DispensationVerification(eligibility,
                    machine.verify(request.ins(), request.prescriptionReference(), token));
        });
    }
}
