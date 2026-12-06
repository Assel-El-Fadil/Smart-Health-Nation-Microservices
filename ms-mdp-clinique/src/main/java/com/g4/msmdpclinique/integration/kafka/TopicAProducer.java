package com.g4.msmdpclinique.integration.kafka;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Topic A (DPI_Reference.md §4.4): the updated dossier of a patient who granted {@code research_consent}.
 * Placeholder: the write paths already call it, but nothing is published until the producer is built (BACKLOG
 * item 2, which needs the {@code $everything} bundle). Replace the body, not the callers.
 */
@Component
public class TopicAProducer {

    private static final Logger log = LoggerFactory.getLogger(TopicAProducer.class);

    /** Called after a durable write on a patient whose research consent is granted. */
    public void publishDossier(String patientId) {
        log.debug("Topic A not built yet: dossier of {} not published", patientId);
    }
}
