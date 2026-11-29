package com.g1.msfacturationamo.integration;

import com.g1.msfacturationamo.web.dto.FseValidatedEvent;

/** Extension point for the outbox adapter (Member 4); no Kafka dependency here. */
public interface FseValidatedEventPublisher {

    void publish(FseValidatedEvent event);
}
