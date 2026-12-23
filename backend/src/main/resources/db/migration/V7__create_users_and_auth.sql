CREATE TABLE app_users (
    id BIGINT NOT NULL AUTO_INCREMENT,
    email VARCHAR(255) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    name VARCHAR(80) NOT NULL,
    role VARCHAR(20) NOT NULL,
    participant_id VARCHAR(64) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_app_users_email
        UNIQUE (email),
    CONSTRAINT uk_app_users_participant
        UNIQUE (participant_id),
    CONSTRAINT fk_app_users_participant
        FOREIGN KEY (participant_id) REFERENCES fan_participants (participant_id)
) ENGINE=InnoDB;

CREATE INDEX idx_app_users_role
    ON app_users (role);
