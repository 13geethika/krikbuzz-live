ALTER TABLE cricket_matches
    ADD COLUMN overs_limit INT NOT NULL DEFAULT 20,
    ADD COLUMN innings_limit INT NOT NULL DEFAULT 2,
    ADD COLUMN target_runs INT,
    ADD COLUMN result VARCHAR(255),
    ADD COLUMN striker VARCHAR(80),
    ADD COLUMN non_striker VARCHAR(80),
    ADD COLUMN current_bowler VARCHAR(80),
    ADD COLUMN previous_bowler VARCHAR(80),
    ADD COLUMN next_batter_index INT NOT NULL DEFAULT 2,
    ADD COLUMN next_bowler_index INT NOT NULL DEFAULT 1,
    ADD COLUMN last_delivery_seq BIGINT NOT NULL DEFAULT 0;

UPDATE cricket_matches m
SET m.last_delivery_seq = COALESCE(
    (SELECT MAX(b.sequence_number) FROM ball_deliveries b WHERE b.match_id = m.id),
    0
);

CREATE TABLE match_innings (
    id BIGINT NOT NULL AUTO_INCREMENT,
    match_id VARCHAR(64) NOT NULL,
    innings_number INT NOT NULL,
    batting_team VARCHAR(80) NOT NULL,
    bowling_team VARCHAR(80) NOT NULL,
    total_runs INT NOT NULL,
    wickets INT NOT NULL,
    legal_balls INT NOT NULL,
    target_runs INT,
    completed BOOLEAN NOT NULL DEFAULT FALSE,
    result VARCHAR(255),
    created_at TIMESTAMP(6) NOT NULL,
    updated_at TIMESTAMP(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_match_innings_number UNIQUE (match_id, innings_number),
    CONSTRAINT fk_match_innings_match FOREIGN KEY (match_id)
        REFERENCES cricket_matches (id)
) ENGINE=InnoDB;

INSERT INTO match_innings (
    match_id,
    innings_number,
    batting_team,
    bowling_team,
    total_runs,
    wickets,
    legal_balls,
    completed,
    created_at,
    updated_at
)
SELECT
    m.id,
    b.innings,
    CASE WHEN MOD(b.innings, 2) = 1 THEN m.team1 ELSE m.team2 END,
    CASE WHEN MOD(b.innings, 2) = 1 THEN m.team2 ELSE m.team1 END,
    SUM(b.total_runs),
    SUM(CASE WHEN b.wicket THEN 1 ELSE 0 END),
    SUM(CASE WHEN b.legal_delivery THEN 1 ELSE 0 END),
    b.innings < m.current_innings OR m.status = 'COMPLETED',
    CURRENT_TIMESTAMP(6),
    CURRENT_TIMESTAMP(6)
FROM ball_deliveries b
JOIN cricket_matches m ON m.id = b.match_id
GROUP BY m.id, b.innings, m.team1, m.team2, m.current_innings, m.status;

INSERT INTO match_innings (
    match_id,
    innings_number,
    batting_team,
    bowling_team,
    total_runs,
    wickets,
    legal_balls,
    completed,
    created_at,
    updated_at
)
SELECT
    m.id,
    m.current_innings,
    CASE WHEN MOD(m.current_innings, 2) = 1 THEN m.team1 ELSE m.team2 END,
    CASE WHEN MOD(m.current_innings, 2) = 1 THEN m.team2 ELSE m.team1 END,
    m.total_runs,
    m.wickets,
    m.legal_balls,
    m.status = 'COMPLETED',
    CURRENT_TIMESTAMP(6),
    CURRENT_TIMESTAMP(6)
FROM cricket_matches m
WHERE NOT EXISTS (
    SELECT 1
    FROM match_innings i
    WHERE i.match_id = m.id AND i.innings_number = m.current_innings
);

UPDATE match_innings current_innings
JOIN cricket_matches m ON m.id = current_innings.match_id
LEFT JOIN match_innings first_innings
    ON first_innings.match_id = m.id AND first_innings.innings_number = 1
SET current_innings.total_runs = m.total_runs,
    current_innings.wickets = m.wickets,
    current_innings.legal_balls = m.legal_balls,
    current_innings.target_runs = CASE
        WHEN m.current_innings = 2 AND first_innings.id IS NOT NULL
            THEN first_innings.total_runs + 1
        ELSE NULL
    END,
    m.target_runs = CASE
        WHEN m.current_innings = 2 AND first_innings.id IS NOT NULL
            THEN first_innings.total_runs + 1
        ELSE NULL
    END
WHERE current_innings.innings_number = m.current_innings;

UPDATE cricket_matches m
SET m.striker = CASE WHEN MOD(m.current_innings, 2) = 1 THEN 'Aarav Mehta' ELSE 'Oliver Bennett' END,
    m.non_striker = CASE WHEN MOD(m.current_innings, 2) = 1 THEN 'Kabir Rao' ELSE 'Noah Williams' END,
    m.current_bowler = CASE WHEN MOD(m.current_innings, 2) = 1 THEN 'Jack Morgan' ELSE 'Arjun Nair' END;
