ALTER TABLE cricket_matches
    ADD COLUMN current_cycle INT NOT NULL DEFAULT 1;

ALTER TABLE match_innings
    ADD COLUMN cycle_number INT NOT NULL DEFAULT 1;

ALTER TABLE match_innings
    ADD CONSTRAINT uk_match_innings_cycle_number
        UNIQUE (match_id, cycle_number, innings_number);

ALTER TABLE match_innings
    DROP INDEX uk_match_innings_number;

UPDATE match_innings
SET cycle_number = FLOOR((GREATEST(innings_number, 1) - 1) / 2) + 1,
    innings_number = MOD(GREATEST(innings_number, 1) - 1, 2) + 1;

ALTER TABLE ball_deliveries
    ADD COLUMN cycle_number INT NOT NULL DEFAULT 1;

UPDATE ball_deliveries
SET cycle_number = FLOOR((GREATEST(innings, 1) - 1) / 2) + 1,
    innings = MOD(GREATEST(innings, 1) - 1, 2) + 1;

UPDATE cricket_matches
SET current_cycle = FLOOR((GREATEST(current_innings, 1) - 1) / 2) + 1,
    current_innings = MOD(GREATEST(current_innings, 1) - 1, 2) + 1;

ALTER TABLE match_predictions
    ADD COLUMN cycle_number INT NOT NULL DEFAULT 1;

ALTER TABLE match_predictions
    ADD CONSTRAINT uk_match_prediction_cycle_window
        UNIQUE (match_id, cycle_number, innings_number, over_number, participant_id);

ALTER TABLE match_predictions
    DROP INDEX uk_match_prediction_window,
    DROP INDEX idx_match_prediction_resolution;

UPDATE match_predictions
SET cycle_number = FLOOR((GREATEST(innings_number, 1) - 1) / 2) + 1,
    innings_number = MOD(GREATEST(innings_number, 1) - 1, 2) + 1,
    predicted_runs = CASE
        WHEN predicted_runs <= 5 THEN 0
        WHEN predicted_runs <= 10 THEN 1
        ELSE 2
    END;

ALTER TABLE match_predictions
    CHANGE COLUMN predicted_runs predicted_run_bucket INT NOT NULL,
    RENAME INDEX uk_match_prediction_cycle_window TO uk_match_prediction_window;

CREATE INDEX idx_match_prediction_resolution
    ON match_predictions (match_id, cycle_number, innings_number, over_number, resolved);
