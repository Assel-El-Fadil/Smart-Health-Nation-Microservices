package com.g1.msfacturationamo.integration;

import com.g1.msfacturationamo.web.dto.FseValidatedEvent;

/** Q10: no Kafka, no outbox, no emission in dev/test. */
public class NoOpFseValidatedEventPublisher implements FseValidatedEventPublisher {

    @Override
    public void publish(FseValidatedEvent event) {
        // Intentionally empty.
    }
}
