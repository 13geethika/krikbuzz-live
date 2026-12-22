package com.krikbuzz.live.entity;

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
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;

@Entity
@Table(
        name = "match_predictions",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_match_prediction_window",
                columnNames = {"match_id", "innings_number", "over_number", "participant_id"}
        )
)
public class MatchPrediction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "match_id",
            nullable = false,
            foreignKey = @ForeignKey(name = "fk_match_prediction_match")
    )
    private Match match;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "participant_id",
            nullable = false,
            foreignKey = @ForeignKey(name = "fk_match_prediction_participant")
    )
    private FanParticipant participant;

    @Column(name = "innings_number", nullable = false)
    private int inningsNumber;

    @Column(name = "over_number", nullable = false)
    private int overNumber;

    @Column(name = "predicted_runs", nullable = false)
    private int predictedRuns;

    @Column(name = "predicted_wicket", nullable = false)
    private boolean predictedWicket;

    @Column(name = "actual_runs")
    private Integer actualRuns;

    @Column(name = "actual_wicket")
    private Boolean actualWicket;

    @Column(name = "points_awarded", nullable = false)
    private int pointsAwarded;

    @Column(nullable = false)
    private boolean resolved;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "resolved_at")
    private Instant resolvedAt;

    protected MatchPrediction() {
    }

    public MatchPrediction(
            Match match,
            FanParticipant participant,
            int inningsNumber,
            int overNumber,
            int predictedRuns,
            boolean predictedWicket
    ) {
        this.match = match;
        this.participant = participant;
        this.inningsNumber = inningsNumber;
        this.overNumber = overNumber;
        this.predictedRuns = predictedRuns;
        this.predictedWicket = predictedWicket;
    }

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    public void resolve(int actualRuns, boolean actualWicket, int pointsAwarded, Instant resolvedAt) {
        this.actualRuns = actualRuns;
        this.actualWicket = actualWicket;
        this.pointsAwarded = pointsAwarded;
        this.resolved = true;
        this.resolvedAt = resolvedAt;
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

    public int getInningsNumber() {
        return inningsNumber;
    }

    public int getOverNumber() {
        return overNumber;
    }

    public int getPredictedRuns() {
        return predictedRuns;
    }

    public boolean isPredictedWicket() {
        return predictedWicket;
    }

    public Integer getActualRuns() {
        return actualRuns;
    }

    public Boolean getActualWicket() {
        return actualWicket;
    }

    public int getPointsAwarded() {
        return pointsAwarded;
    }

    public boolean isResolved() {
        return resolved;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getResolvedAt() {
        return resolvedAt;
    }
}
