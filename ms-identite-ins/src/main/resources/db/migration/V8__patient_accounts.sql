-- =====================================================================
-- V8: login accounts for patients.
-- A patient logs in like everyone else (CIN + one-time password sent to the account e-mail), so
-- the person needs a users row holding the PATIENT role. compte_patient links that account to
-- the patient's MPI identity (patient table, LOT 3): the token claim "ins" is read through it.
--  * one MPI identity has at most one account (uk_compte_patient_patient);
--  * the account's CIN is the identity's CNIE (checked by the service at creation).
-- Created by a SUPER_ADMIN, the back-office client or a RECEPTIONNISTE (/comptes/patients).
-- =====================================================================

CREATE TABLE compte_patient (
    user_id    BIGINT NOT NULL,
    patient_id BIGINT NOT NULL,
    PRIMARY KEY (user_id),
    CONSTRAINT uk_compte_patient_patient UNIQUE (patient_id),
    CONSTRAINT fk_compte_patient_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_compte_patient_patient FOREIGN KEY (patient_id) REFERENCES patient (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;
