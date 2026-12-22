CREATE TABLE match_commentary (
    id BIGINT NOT NULL AUTO_INCREMENT,
    match_id VARCHAR(64) NOT NULL,
    delivery_sequence BIGINT NOT NULL,
    event_type VARCHAR(32) NOT NULL,
    commentary_source VARCHAR(16) NOT NULL,
    innings INT NOT NULL,
    over_number INT NOT NULL,
    ball_number INT NOT NULL,
    batsman VARCHAR(80) NOT NULL,
    bowler VARCHAR(80) NOT NULL,
    commentary_text VARCHAR(400) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_match_commentary_event
        UNIQUE (match_id, delivery_sequence, event_type),
    CONSTRAINT fk_match_commentary_match
        FOREIGN KEY (match_id) REFERENCES cricket_matches (id),
    CONSTRAINT fk_match_commentary_delivery
        FOREIGN KEY (match_id, delivery_sequence)
        REFERENCES ball_deliveries (match_id, sequence_number)
) ENGINE=InnoDB;

CREATE INDEX idx_match_commentary_latest
    ON match_commentary (match_id, created_at, id);
