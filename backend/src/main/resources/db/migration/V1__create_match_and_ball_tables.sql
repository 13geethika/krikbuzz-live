CREATE TABLE cricket_matches (
    id VARCHAR(64) NOT NULL,
    match_name VARCHAR(128) NOT NULL,
    team1 VARCHAR(80) NOT NULL,
    team2 VARCHAR(80) NOT NULL,
    status VARCHAR(20) NOT NULL,
    current_innings INT NOT NULL,
    total_runs INT NOT NULL,
    wickets INT NOT NULL,
    legal_balls INT NOT NULL,
    created_at TIMESTAMP(6) NOT NULL,
    updated_at TIMESTAMP(6) NOT NULL,
    PRIMARY KEY (id)
) ENGINE=InnoDB;

CREATE TABLE ball_deliveries (
    id BIGINT NOT NULL AUTO_INCREMENT,
    match_id VARCHAR(64) NOT NULL,
    sequence_number BIGINT NOT NULL,
    innings INT NOT NULL,
    over_number INT NOT NULL,
    ball_number INT NOT NULL,
    batsman VARCHAR(80) NOT NULL,
    bowler VARCHAR(80) NOT NULL,
    runs INT NOT NULL,
    extras INT NOT NULL,
    extra_type VARCHAR(16) NOT NULL,
    total_runs INT NOT NULL,
    wicket BOOLEAN NOT NULL,
    wicket_type VARCHAR(32),
    legal_delivery BOOLEAN NOT NULL,
    created_at TIMESTAMP(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_ball_match_seq UNIQUE (match_id, sequence_number),
    CONSTRAINT fk_ball_delivery_match FOREIGN KEY (match_id)
        REFERENCES cricket_matches (id)
) ENGINE=InnoDB;

CREATE INDEX idx_ball_match_innings_seq
    ON ball_deliveries (match_id, innings, sequence_number);
