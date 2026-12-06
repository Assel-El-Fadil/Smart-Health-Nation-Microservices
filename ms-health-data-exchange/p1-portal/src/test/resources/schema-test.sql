CREATE TABLE IF NOT EXISTS exchange_requests (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    patient_ins VARCHAR(64) NOT NULL,
    encounter_id VARCHAR(100),
    requesting_doctor_inpe VARCHAR(64) NOT NULL,
    source_hospital_id VARCHAR(64) NOT NULL,
    target_hospital_id VARCHAR(64) NOT NULL,
    document_reference VARCHAR(255),
    reason VARCHAR(500) NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    created_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS exchange_request_events (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    request_id BIGINT NOT NULL,
    event_type VARCHAR(60) NOT NULL,
    actor_id VARCHAR(100),
    details VARCHAR(500),
    created_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_exchange_event_request FOREIGN KEY (request_id) REFERENCES exchange_requests(id)
);
