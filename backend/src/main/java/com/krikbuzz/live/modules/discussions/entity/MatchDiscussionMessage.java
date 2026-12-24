package com.krikbuzz.live.modules.discussions.entity;

import com.krikbuzz.live.modules.matches.entity.Match;
import com.krikbuzz.live.modules.predictions.entity.FanParticipant;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.Index;

import java.time.Instant;

@Entity
@Table(
        name = "match_discussion_messages",
        indexes = {
                @Index(name = "idx_discussion_match_cursor", columnList = "match_id,id"),
                @Index(name = "idx_discussion_parent", columnList = "parent_message_id")
        }
)
public class MatchDiscussionMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "match_id",
            nullable = false,
            foreignKey = @ForeignKey(name = "fk_discussion_match")
    )
    private Match match;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "participant_id",
            nullable = false,
            foreignKey = @ForeignKey(name = "fk_discussion_participant")
    )
    private FanParticipant participant;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(
            name = "parent_message_id",
            foreignKey = @ForeignKey(name = "fk_discussion_parent")
    )
    private MatchDiscussionMessage parentMessage;

    @Column(name = "message_content", length = 500, nullable = false)
    private String content;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected MatchDiscussionMessage() {
    }

    public MatchDiscussionMessage(
            Match match,
            FanParticipant participant,
            MatchDiscussionMessage parentMessage,
            String content
    ) {
        this.match = match;
        this.participant = participant;
        this.parentMessage = parentMessage;
        this.content = content;
    }

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    public Long getId() {
        return id;
    }

    public Match getMatch() {
        return match;
    }

    public FanParticipant getParticipant() {
        return participant;
    }

    public MatchDiscussionMessage getParentMessage() {
        return parentMessage;
    }

    public String getContent() {
        return content;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
