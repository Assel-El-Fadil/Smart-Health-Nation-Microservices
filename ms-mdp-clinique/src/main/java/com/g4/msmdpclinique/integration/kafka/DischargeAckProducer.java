package com.g4.msmdpclinique.integration.kafka;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.g4.msmdpclinique.config.MdpProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

/**
 * Tells G5 how a finalized discharge ended, so that it can leave {@code WAITING_G4_SYNC}:
 * {@code {eventId, dischargeId, status: SUCCESS|FAILED, reason}}, keyed by the {@code eventId}. The topic and this
 * shape are our proposal, still to be confirmed by G5 (BACKLOG.md).
 */
@Component
public class DischargeAckProducer {

    static final String SUCCESS = "SUCCESS";
    static final String FAILED = "FAILED";
    /** For a failure that was not a refusal of the message: retried, then given up. */
    static final String PROCESSING_ERROR = "processing_error";

    private static final Logger log = LoggerFactory.getLogger(DischargeAckProducer.class);

    private final KafkaTemplate<String, String> template;
    private final ObjectMapper json;
    private final String topic;

    public DischargeAckProducer(KafkaTemplate<String, String> template, ObjectMapper json,
                                MdpProperties properties) {
        this.template = template;
        this.json = json;
        this.topic = properties.kafka().topics().outboundAck();
    }

    record Ack(String eventId, Long dischargeId, String status, String reason) {
    }

    public void success(String eventId, Long dischargeId) {
        send(new Ack(eventId, dischargeId, SUCCESS, null));
    }

    /**
     * For a Topic B message that is given up on. {@code reason} is a code, never the failure's own message. A payload
     * from which no {@code eventId} can be read gets no acknowledgement: there is nothing G5 could match it with.
     */
    public void failed(String payload, Throwable failure) {
        JsonNode message;
        try {
            message = payload == null ? null : json.readTree(payload);
        } catch (JsonProcessingException e) {
            message = null;
        }
        String eventId = message == null ? null : message.path("eventId").asText(null);
        if (eventId == null || eventId.isBlank()) {
            log.warn("Topic B message without a readable eventId dead-lettered: no acknowledgement sent");
            return;
        }
        JsonNode dischargeId = message.path("dischargeId");
        send(new Ack(eventId, dischargeId.canConvertToLong() ? dischargeId.asLong() : null, FAILED, reason(failure)));
    }

    private static String reason(Throwable failure) {
        for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
            if (cause instanceof TopicBRejected rejected) {
                return rejected.reason();
            }
        }
        return PROCESSING_ERROR;
    }

    /** Asynchronous, like Topic A: a failure to deliver is only logged. */
    private void send(Ack ack) {
        String payload;
        try {
            payload = json.writeValueAsString(ack);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Acknowledgement not serializable", e);
        }
        template.send(topic, ack.eventId(), payload).whenComplete((result, failure) -> {
            if (failure != null) {
                log.warn("{} acknowledgement of {} not published on {}: {}", ack.status(), ack.eventId(), topic,
                        failure.toString());
            }
        });
    }
}
