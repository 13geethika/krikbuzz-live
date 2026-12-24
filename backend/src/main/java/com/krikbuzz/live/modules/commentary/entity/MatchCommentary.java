package com.krikbuzz.live.modules.commentary.entity;

import com.krikbuzz.live.modules.matches.entity.Match;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;

@Entity
@Table(
        name = "match_commentary",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_match_commentary_event",
                columnNames = {"match_id", "delivery_sequence", "event_type"}
        )
)
public class MatchCommentary {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "match_id",
            nullable = false,
            foreignKey = @ForeignKey(name = "fk_match_commentary_match")
    )
    private Match match;

    @Column(name = "delivery_sequence", nullable = false)
    private long deliverySeq;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", length = 32, nullable = false)
    private CommentaryEventType eventType;

    @Enumerated(EnumType.STRING)
    @Column(name = "commentary_source", length = 16, nullable = false)
    private CommentarySource source;

    @Column(nullable = false)
    private int innings;

    @Column(name = "over_number", nullable = false)
    private int overNumber;

    @Column(name = "ball_number", nullable = false)
    private int ballNumber;

    @Column(length = 80, nullable = false)
    private String batsman;

    @Column(length = 80, nullable = false)
    private String bowler;

    @Column(name = "commentary_text", length = 400, nullable = false)
    private String commentaryText;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected MatchCommentary() {
    }

    public MatchCommentary(
            Match match,
            long deliverySeq,
            CommentaryEventType eventType,
            CommentarySource source,
            int innings,
            int overNumber,
            int ballNumber,
            String batsman,
            String bowler,
            String commentaryText
    ) {
        this.match = match;
        this.deliverySeq = deliverySeq;
        this.eventType = eventType;
        this.source = source;
        this.innings = innings;
        this.overNumber = overNumber;
        this.ballNumber = ballNumber;
        this.batsman = batsman;
        this.bowler = bowler;
        this.commentaryText = commentaryText;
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

    public long getDeliverySeq() {
        return deliverySeq;
    }

    public CommentaryEventType getEventType() {
        return eventType;
    }

    public CommentarySource getSource() {
        return source;
    }

    public int getInnings() {
        return innings;
    }

    public int getOverNumber() {
        return overNumber;
    }

    public int getBallNumber() {
        return ballNumber;
    }

    public String getBatsman() {
        return batsman;
    }

    public String getBowler() {
        return bowler;
    }

    public String getCommentaryText() {
        return commentaryText;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
