CREATE TABLE pharmacy_opening_hours (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    pharmacy_code VARCHAR(64) NOT NULL REFERENCES pharmacy_office(code) ON DELETE CASCADE,
    day_of_week   SMALLINT NOT NULL CHECK (day_of_week BETWEEN 1 AND 7),
    opens_at      TIME NOT NULL,
    closes_at     TIME NOT NULL,
    active        BOOLEAN NOT NULL DEFAULT TRUE,
    updated_by    VARCHAR(128) NOT NULL,
    updated_at    TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pharmacy_opening_hours_order CHECK (closes_at > opens_at),
    CONSTRAINT pharmacy_opening_hours_unique_slot
        UNIQUE (pharmacy_code, day_of_week, opens_at, closes_at)
);

CREATE INDEX pharmacy_opening_hours_lookup
    ON pharmacy_opening_hours (pharmacy_code, day_of_week, active);

CREATE TABLE pharmacy_duty_roster (
    id              UUID PRIMARY KEY,
    pharmacy_code   VARCHAR(64) NOT NULL REFERENCES pharmacy_office(code) ON DELETE CASCADE,
    starts_at       TIMESTAMPTZ NOT NULL,
    ends_at         TIMESTAMPTZ NOT NULL,
    duty_type       VARCHAR(24) NOT NULL CHECK (duty_type IN ('WEEKEND', 'HOLIDAY', 'EMERGENCY')),
    status          VARCHAR(16) NOT NULL DEFAULT 'PENDING'
                    CHECK (status IN ('PENDING', 'PUBLISHED', 'REJECTED', 'CANCELLED')),
    proposed_by_uid VARCHAR(128) NOT NULL,
    reviewed_by_uid VARCHAR(128),
    reviewed_at     TIMESTAMPTZ,
    review_note     VARCHAR(500),
    created_at      TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pharmacy_duty_roster_order CHECK (ends_at > starts_at),
    CONSTRAINT pharmacy_duty_roster_review_state CHECK (
        (status = 'PENDING' AND reviewed_at IS NULL AND reviewed_by_uid IS NULL)
        OR (status IN ('PUBLISHED', 'REJECTED', 'CANCELLED')
            AND reviewed_at IS NOT NULL AND reviewed_by_uid IS NOT NULL)
    )
);

CREATE INDEX pharmacy_duty_roster_public_lookup
    ON pharmacy_duty_roster (pharmacy_code, status, starts_at, ends_at);

CREATE INDEX pharmacy_duty_roster_review_queue
    ON pharmacy_duty_roster (status, starts_at);

CREATE TABLE pharmacy_schedule_audit (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    pharmacy_code VARCHAR(64) NOT NULL,
    actor_uid     VARCHAR(128) NOT NULL,
    entity_type   VARCHAR(32) NOT NULL CHECK (entity_type IN ('OPENING_HOURS', 'DUTY')),
    entity_id     VARCHAR(128),
    operation     VARCHAR(32) NOT NULL,
    details       JSONB NOT NULL DEFAULT '{}'::jsonb,
    occurred_at   TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX pharmacy_schedule_audit_lookup
    ON pharmacy_schedule_audit (pharmacy_code, occurred_at DESC);
