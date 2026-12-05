CREATE TABLE IF NOT EXISTS exchange_requests (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    request_reference VARCHAR(36) NOT NULL UNIQUE,
    patient_ins VARCHAR(64) NOT NULL,
    patient_reference VARCHAR(100) NOT NULL,
    encounter_id VARCHAR(100) NULL,
    requesting_user_id VARCHAR(100) NOT NULL,
    requesting_doctor_inpe VARCHAR(64) NOT NULL,
    source_hospital_id VARCHAR(64) NOT NULL,
    target_hospital_id VARCHAR(64) NOT NULL,
    document_category VARCHAR(64) NOT NULL,
    document_reference VARCHAR(255) NULL,
    reason VARCHAR(500) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    created_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    expires_at TIMESTAMP(3) NOT NULL
);

CREATE TABLE IF NOT EXISTS exchange_request_events (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    request_id BIGINT NOT NULL,
    event_type VARCHAR(60) NOT NULL,
    actor_id VARCHAR(100) NULL,
    details VARCHAR(500) NULL,
    created_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    CONSTRAINT fk_exchange_event_request
        FOREIGN KEY (request_id) REFERENCES exchange_requests(id)
        ON DELETE RESTRICT
);
