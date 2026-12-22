CREATE TABLE match_discussion_messages (
    id BIGINT NOT NULL AUTO_INCREMENT,
    match_id VARCHAR(64) NOT NULL,
    participant_id VARCHAR(64) NOT NULL,
    parent_message_id BIGINT,
    message_content VARCHAR(500) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_discussion_match
        FOREIGN KEY (match_id) REFERENCES cricket_matches (id),
    CONSTRAINT fk_discussion_participant
        FOREIGN KEY (participant_id) REFERENCES fan_participants (participant_id),
    CONSTRAINT fk_discussion_parent
        FOREIGN KEY (parent_message_id) REFERENCES match_discussion_messages (id)
) ENGINE=InnoDB;

CREATE INDEX idx_discussion_match_cursor
    ON match_discussion_messages (match_id, id);

CREATE INDEX idx_discussion_parent
    ON match_discussion_messages (parent_message_id);
