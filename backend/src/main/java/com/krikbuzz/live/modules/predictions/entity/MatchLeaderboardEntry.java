package com.krikbuzz.live.modules.predictions.entity;

import com.krikbuzz.live.modules.matches.entity.Match;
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
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;

@Entity
@Table(
        name = "match_leaderboard_entries",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_match_leaderboard_participant",
                columnNames = {"match_id", "participant_id"}
        )
)
public class MatchLeaderboardEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "match_id",
            nullable = false,
            foreignKey = @ForeignKey(name = "fk_match_leaderboard_match")
    )
    private Match match;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "participant_id",
            nullable = false,
            foreignKey = @ForeignKey(name = "fk_match_leaderboard_participant")
    )
    private FanParticipant participant;

    @Column(name = "total_points", nullable = false)
    private int totalPoints;

    @Column(name = "resolved_predictions", nullable = false)
    private int resolvedPredictions;

    @Column(name = "correct_run_predictions", nullable = false)
    private int correctRunPredictions;

    @Column(name = "correct_wicket_predictions", nullable = false)
    private int correctWicketPredictions;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected MatchLeaderboardEntry() {
    }

    public MatchLeaderboardEntry(Match match, FanParticipant participant) {
        this.match = match;
        this.participant = participant;
    }

    public void recordResolvedPrediction(int points, boolean exactRuns, boolean exactWicket) {
        totalPoints += points;
        resolvedPredictions++;
        if (exactRuns) {
            correctRunPredictions++;
        }
        if (exactWicket) {
            correctWicketPredictions++;
        }
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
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

    public int getTotalPoints() {
        return totalPoints;
    }

    public int getResolvedPredictions() {
        return resolvedPredictions;
    }

    public int getCorrectRunPredictions() {
        return correctRunPredictions;
    }

    public int getCorrectWicketPredictions() {
        return correctWicketPredictions;
    }
}
