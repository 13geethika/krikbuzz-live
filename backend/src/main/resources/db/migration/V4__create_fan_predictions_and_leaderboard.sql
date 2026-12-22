CREATE TABLE fan_participants (
    participant_id VARCHAR(64) NOT NULL,
    display_name VARCHAR(80) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL,
    PRIMARY KEY (participant_id)
) ENGINE=InnoDB;

CREATE TABLE match_predictions (
    id BIGINT NOT NULL AUTO_INCREMENT,
    match_id VARCHAR(64) NOT NULL,
    participant_id VARCHAR(64) NOT NULL,
    innings_number INT NOT NULL,
    over_number INT NOT NULL,
    predicted_runs INT NOT NULL,
    predicted_wicket BOOLEAN NOT NULL,
    actual_runs INT,
    actual_wicket BOOLEAN,
    points_awarded INT NOT NULL DEFAULT 0,
    resolved BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP(6) NOT NULL,
    resolved_at TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_match_prediction_window
        UNIQUE (match_id, innings_number, over_number, participant_id),
    CONSTRAINT fk_match_prediction_match
        FOREIGN KEY (match_id) REFERENCES cricket_matches (id),
    CONSTRAINT fk_match_prediction_participant
        FOREIGN KEY (participant_id) REFERENCES fan_participants (participant_id)
) ENGINE=InnoDB;

CREATE INDEX idx_match_prediction_resolution
    ON match_predictions (match_id, innings_number, over_number, resolved);

CREATE TABLE match_leaderboard_entries (
    id BIGINT NOT NULL AUTO_INCREMENT,
    match_id VARCHAR(64) NOT NULL,
    participant_id VARCHAR(64) NOT NULL,
    total_points INT NOT NULL DEFAULT 0,
    resolved_predictions INT NOT NULL DEFAULT 0,
    correct_run_predictions INT NOT NULL DEFAULT 0,
    correct_wicket_predictions INT NOT NULL DEFAULT 0,
    created_at TIMESTAMP(6) NOT NULL,
    updated_at TIMESTAMP(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_match_leaderboard_participant
        UNIQUE (match_id, participant_id),
    CONSTRAINT fk_match_leaderboard_match
        FOREIGN KEY (match_id) REFERENCES cricket_matches (id),
    CONSTRAINT fk_match_leaderboard_participant
        FOREIGN KEY (participant_id) REFERENCES fan_participants (participant_id)
) ENGINE=InnoDB;

CREATE INDEX idx_match_leaderboard_rank
    ON match_leaderboard_entries (match_id, total_points, correct_run_predictions, correct_wicket_predictions);
