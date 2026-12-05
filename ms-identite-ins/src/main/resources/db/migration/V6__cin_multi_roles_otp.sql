-- =====================================================================
-- V6: CIN + OTP login and several roles per person.
--  * users.cin: the person's CIN (CNIE), unique, the login identifier for every role except
--    SUPER_ADMIN. Nullable only for accounts created before V6 (they need a CIN to log in).
--  * users.password_hash: nullable; only SUPER_ADMIN accounts log in with e-mail + password.
--  * user_roles: one row per (account, role) instead of the single users.role column.
--  * affectation_etablissement.role: an affectation belongs to one role of the account (rules
--    differ per role: a MEDECIN may have many, a RECEPTIONNISTE one active).
--  * otp_challenge: the pending one-time password of an account (hash only, one per account).
-- =====================================================================

ALTER TABLE users
    ADD COLUMN cin VARCHAR(16) DEFAULT NULL AFTER prenom,
    MODIFY password_hash VARCHAR(255) DEFAULT NULL,
    ADD CONSTRAINT uk_users_cin UNIQUE (cin);

CREATE TABLE user_roles (
    user_id BIGINT      NOT NULL,
    role    VARCHAR(32) NOT NULL,                   -- com.g1.msidentiteins.entity.Role
    PRIMARY KEY (user_id, role),
    CONSTRAINT fk_user_roles_user FOREIGN KEY (user_id) REFERENCES users (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE INDEX ix_user_roles_role ON user_roles (role);

INSERT INTO user_roles (user_id, role)
SELECT id, role FROM users;

DROP INDEX ix_users_role ON users;
ALTER TABLE users DROP COLUMN role;

-- Every account had exactly one role before V6: its affectations belong to that role.
ALTER TABLE affectation_etablissement ADD COLUMN role VARCHAR(32) DEFAULT NULL AFTER user_id;

UPDATE affectation_etablissement a
    JOIN user_roles r ON r.user_id = a.user_id
SET a.role = r.role;

ALTER TABLE affectation_etablissement
    MODIFY role VARCHAR(32) NOT NULL,
    DROP INDEX uk_affectation_user_etablissement,
    ADD CONSTRAINT uk_affectation_user_role_etablissement UNIQUE (user_id, role, etablissement_id);

CREATE TABLE otp_challenge (
    user_id      BIGINT       NOT NULL,
    code_hash    VARCHAR(255) NOT NULL,             -- {bcrypt}... never the code itself
    expires_at   DATETIME(6)  NOT NULL,
    sent_at      DATETIME(6)  NOT NULL,
    attempts     INT          NOT NULL DEFAULT 0,
    PRIMARY KEY (user_id),
    CONSTRAINT fk_otp_challenge_user FOREIGN KEY (user_id) REFERENCES users (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;
